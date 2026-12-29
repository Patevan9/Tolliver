package com.example.scoutface.brain

/**
 * The hand that comes up to rest under his mouth when an answer takes a while. It only
 * watches the thinking and speaking flags; nothing ever waits for it.
 */
class ScoutThinkingHand {
    /** 0 = out of sight, 1 = resting in place. */
    var up = 0f
        private set

    /** Which hand: chosen as it starts to rise, so it never swaps sides in view. */
    var mirrored = false
        private set

    private var thinkingMs = 0f
    private var pausedMs = 0f
    private var progress = 0f

    val isVisible get() = up > 0f

    /** Resting in place: nothing about the hand needs drawing at full speed. */
    val isMoving get() = progress > 0f && progress < 1f

    fun update(dtMs: Float, thinking: Boolean, speaking: Boolean, lookingLeft: Boolean) {
        if (thinking && !speaking) {
            thinkingMs += dtMs
            pausedMs = 0f
        } else {
            // A short gap (one brain handing over to the other) is still the same thought.
            // His mouth needs the space to talk, so speaking always starts a new wait.
            pausedMs += dtMs
            if (speaking || pausedMs > SAME_THOUGHT_MS) thinkingMs = 0f
        }
        val wanted = thinking && !speaking && thinkingMs >= WAIT_MS
        if (wanted && progress == 0f) mirrored = lookingLeft
        progress = (progress + if (wanted) dtMs / RISE_MS else -dtMs / LOWER_MS).coerceIn(0f, 1f)
        up = progress * progress * (3f - 2f * progress)
    }

    fun reset() {
        up = 0f; progress = 0f; thinkingMs = 0f; pausedMs = 0f
    }

    companion object {
        /** Quick answers never show it. */
        const val WAIT_MS = 2500f
        const val RISE_MS = 700f

        /** Shorter than the pause he already takes before speaking (650 ms), so it is gone in time. */
        const val LOWER_MS = 450f
        const val SAME_THOUGHT_MS = 300f
    }
}
