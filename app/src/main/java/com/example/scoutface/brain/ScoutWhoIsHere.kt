package com.example.scoutface.brain

/**
 * Remembers who he is looking at between looks, so one dim or turned-away moment does not make
 * him forget. Used only for saying a name out loud, never for saving a face.
 *
 * A name needs one sure look, or two likely looks in a row. It is dropped when nobody is there,
 * when somebody leaves, when a look finds another person, or when he can no longer tell.
 */
class ScoutWhoIsHere {
    private var name: String? = null
    private var maybe: String? = null
    private var unclearLooks = 0
    private var lastSeenMs = 0L
    private var lastFaceMs = 0L
    private var faces = 0

    /** Every camera frame that was checked for faces. */
    @Synchronized fun onFaces(count: Int, nowMs: Long) {
        if (count == 0) {
            // A single missed frame is not somebody leaving.
            if (nowMs - lastFaceMs > GONE_MS) { forget(); faces = 0 }
            return
        }
        // Who stayed is not known until the next look.
        if (count < faces) forget()
        faces = count
        lastFaceMs = nowMs
    }

    /** One look at the main face. [score] is null when the match has no real score. */
    @Synchronized fun onLook(found: String?, score: Float?, nowMs: Long) {
        if (found.isNullOrBlank() || score == null) {
            maybe = null
            if (++unclearLooks > UNCLEAR_ALLOWED) name = null
            return
        }
        if (!found.equals(name, ignoreCase = true)) {
            name = null
            val likely = score >= ScoutFaceMatch.LIKELY
            if (score >= ScoutFaceMatch.SURE || (likely && found.equals(maybe, ignoreCase = true))) name = found
            maybe = if (likely) found else null
        }
        unclearLooks = 0
        lastSeenMs = nowMs
    }

    @Synchronized fun forget() { name = null; maybe = null; unclearLooks = 0 }

    @Synchronized fun nameToSay(nowMs: Long): String? = name?.takeIf { nowMs - lastSeenMs <= KEEP_MS }

    private companion object {
        const val GONE_MS = 1_000L
        const val UNCLEAR_ALLOWED = 2
        const val KEEP_MS = 15_000L
    }
}
