package com.example.scoutface

import android.content.Context
import android.graphics.*
import android.os.Looper
import android.util.AttributeSet
import android.view.View
import com.example.scoutface.brain.ExpressionPose
import com.example.scoutface.brain.ScoutBodyLanguage
import com.example.scoutface.brain.ScoutExpressionLayer
import com.example.scoutface.brain.ScoutExpressionPose
import com.example.scoutface.brain.ScoutExpressionPriority
import com.example.scoutface.brain.ScoutHeadTurn
import com.example.scoutface.brain.ScoutSpeechRangeMouth
import com.example.scoutface.brain.ScoutWordBeats
import com.example.scoutface.brain.ScoutThinkingHand
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class ScoutFaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    // ======================================================
    //  PUBLIC API  (called by MainActivity)
    //
    //  All setters are UI-thread-safe.
    //  Background-thread callers are marshaled via post{}.
    //  Booleans skip redraw if value unchanged.
    //  Floats skip redraw if delta < 0.01f.
    // ======================================================

    private var vSpeaking    = false
    private var vListening   = false
    private var vThinking    = false
    private var vDownloading = false
    private var vLookTargetX = 0f
    private var vLookTargetY = 0f
    private var vMicLevel    = 0f
    private var vSpeechLevel = 0f
    private var vBatteryPct  = 100  // 0–100
    private var vVergence    = 0f   // 0..1 — 0=neutral, 1=full near-focus

    fun setSpeaking(s: Boolean) = setOnUiThread {
        if (vSpeaking != s) {
            vSpeaking = s
            if (s) {
                // Speaking Mouth v1: each new speaking dispatch starts fresh
                // in synthetic-fallback mode -- "has a real onRangeStart()
                // event ever been seen" must be scoped per dispatch, never
                // carried over from whatever the previous utterance's TTS
                // engine did or didn't support. See speechRangePulse()'s own
                // doc comment for the full reasoning. speechRangeEstablished
                // is deliberately sticky once true (PR #80 review
                // correction) -- only this per-dispatch reset, or the
                // symmetric one in the !vSpeaking branch of updateLife()/
                // resetFace(), ever clears it back to false.
                speechRangeImpulse      = 0f
                speechRangeEstablished  = false
                wordBeats.reset()
            }
            requestActiveFrame()
        }
    }
    fun setListening(s: Boolean) = setOnUiThread {
        if (!s) vHearing = false
        if (vListening != s) { vListening = s; requestActiveFrame() }
    }
    /** Someone is actually talking, as opposed to the microphone merely being open. */
    fun setHearing(h: Boolean) = setOnUiThread {
        if (vHearing != h) { vHearing = h; requestActiveFrame() }
    }
    /** A face is in view. Separate from setGaze(): someone straight ahead is also gaze 0, 0. */
    fun setPersonPresent(p: Boolean) = setOnUiThread {
        if (vPersonPresent != p) { vPersonPresent = p; requestActiveFrame() }
    }
    fun setThinking(s: Boolean) = setOnUiThread {
        if (vThinking != s) { vThinking = s; if (s) loadHand(); requestActiveFrame() }
    }
    fun setDownloading(s: Boolean) = setOnUiThread {
        if (vDownloading != s) { vDownloading = s; requestActiveFrame() }
    }
    fun setGaze(x: Float, y: Float) = setOnUiThread {
        val nx = x.coerceIn(-80f, 80f)
        val ny = y.coerceIn(-55f, 55f)
        if (abs(vLookTargetX - nx) > 0.5f || abs(vLookTargetY - ny) > 0.5f) {
            vLookTargetX = nx
            vLookTargetY = ny
            requestActiveFrame()
        }
    }
    fun setMicLevel(v: Float) = setOnUiThread {
        val nv = v.coerceIn(0f, 1f)
        if (abs(vMicLevel - nv) > 0.01f) { vMicLevel = nv; requestActiveFrame() }
    }
    fun setSpeechLevel(v: Float) = setOnUiThread {
        val nv = v.coerceIn(0f, 1f)
        if (abs(vSpeechLevel - nv) > 0.01f) { vSpeechLevel = nv; requestActiveFrame() }
    }

    /**
     * Speaking Mouth v1 -- one real speech-timed impulse, reported by
     * MainActivity's TTS `onRangeStart()` callback for the dispatch that
     * currently owns Scout's global speaking state (dispatch-scoped
     * ownership is already resolved by the caller before this is ever
     * invoked -- see `ScoutSpeechDispatchGuard.ownsGlobalSpeakingState()` at
     * that call site; this method has no dispatch-id awareness of its own,
     * exactly like `setSpeaking()` itself never has).
     *
     * Deliberately NOT a reuse of `setSpeechLevel()`/`vSpeechLevel`: that
     * existing path models a continuously-HELD level (a caller pushes the
     * current value; nothing about it decays on its own), which is the
     * right shape for a real amplitude stream but the wrong shape for a
     * fire-and-forget per-word event -- there is no natural "back to zero"
     * for a level that's only ever set, never re-driven between words. This
     * method instead follows the exact same fire-and-forget pulse idiom this
     * class already uses for noticePresence()/pleasedBeat()/uncertainBeat():
     * the caller reports WHEN, this class -- and ScoutSpeechRangeMouth's pure
     * helper functions -- own HOW it rises and decays, entirely in
     * updateLife(). setSpeechLevel()/vSpeechLevel/speechSmooth are completely
     * untouched by this feature and remain exactly as dormant as before.
     *
     * [rangeChars] is the onRangeStart(start, end, ...) span's character
     * length -- a simple, deterministic timing/size heuristic (see
     * ScoutSpeechRangeMouth.impulseMagnitude()), never a claim of real audio
     * amplitude, which onRangeStart() does not provide. Safe to call as
     * often as real range events arrive; each call boosts (never additively
     * stacks past the bounded ceiling) the current impulse.
     *
     * PR #80 review correction: the FIRST call for a given speaking dispatch
     * also latches speechRangeEstablished to true, STICKY for the rest of
     * that dispatch -- see ScoutSpeechRangeMouth.isRangeDriven()'s own doc
     * comment for why this is deliberately not time-windowed. A long gap
     * before the next real event no longer falls back to the synthetic
     * animation; the separately-decaying speechRangeImpulse simply settles
     * toward 0 (mouth closes) until the next event arrives. See
     * updateLife()'s own branch selection for exactly how that's used, and
     * setSpeaking()/resetFace() for where this state is fully cleared back
     * to false at a genuine dispatch boundary.
     */
    fun speechRangePulse(rangeChars: Int) = setOnUiThread {
        val magnitude = ScoutSpeechRangeMouth.impulseMagnitude(
            rangeChars, SPEECH_RANGE_PULSE_MIN, SPEECH_RANGE_PULSE_MAX, SPEECH_RANGE_CHARS_NORMALIZER
        )
        speechRangeImpulse = max(speechRangeImpulse, magnitude)
        wordBeats.onWord(rangeChars)
        speechRangeEstablished = true
        body.onWord(System.currentTimeMillis())
        requestActiveFrame()
    }
    fun setBatteryLevel(pct: Int) = setOnUiThread {
        val np = pct.coerceIn(0, 100)
        if (vBatteryPct != np) { vBatteryPct = np; requestActiveFrame() }
    }
    /**
     * Vergence — how hard Scout is "focusing."
     * 0 = neutral. 1 = full near-focus (irises pull maximally inward).
     * Thinking state also pushes vergence automatically inside updateLife().
     */
    fun setVergence(v: Float) = setOnUiThread {
        val nv = v.coerceIn(0f, 1f)
        if (abs(vVergence - nv) > 0.01f) { vVergence = nv; requestActiveFrame() }
    }

    /**
     * Silent Arrival Acknowledgment v1. A single deliberate brow lift --
     * "I noticed you" -- distinct from the ambient random brow micro-drift
     * (browMicroY/browMicroTarget below) so a random idle twitch can never
     * be mistaken for, or blended into, a deliberate acknowledgment. Callers
     * decide WHEN this fires (once per genuine arrival, never from ambient
     * animation); this method only owns HOW it looks. Safe to call as often
     * as a caller likes -- each call simply (re)starts the hold window, so a
     * caller with its own one-shot latch (as MainActivity's is designed)
     * never needs to worry about this side.
     *
     * Existing gaze tracking (setGaze()) remains entirely responsible for
     * looking toward whoever arrived; this only adds the small expressive
     * accent on top of that, exactly like blinkBrowRelax already does for a
     * blink -- same instant-rise/smooth-decay idiom, just a different
     * trigger, magnitude, and decay time so the two read as clearly
     * different events.
     */
    fun noticePresence() = setOnUiThread {
        noticePulseUntilMs = System.currentTimeMillis() + NOTICE_PULSE_HOLD_MS
        requestActiveFrame()
    }

    /**
     * Emotional Face v1 -- ATTENTIVE. Sustained, not a pulse: mirrors
     * setListening()'s exact shape (a plain boolean the caller keeps
     * up-to-date every frame, smoothed on this side so it rises/falls
     * gently rather than snapping). Callers pass the existing sustained
     * direct-address signal (directAddressStreakStartMs/
     * DIRECT_ADDRESS_SUSTAIN_MS) -- no new detector or debounce lives here;
     * this method only owns how ATTENTIVE looks once the caller has already
     * decided the person has been genuinely, continuously facing Scout long
     * enough. Whether it's actually visible this frame is decided by
     * ScoutExpressionPriority.resolveBrowOwner() in updateLife() -- thinking
     * and listening (which already claim the brow) take priority, and so do
     * PLEASED/UNCERTAIN and PR #73's own arrival pulse, per the approved
     * ownership order.
     */
    fun setAttentive(active: Boolean) = setOnUiThread {
        if (vAttentive != active) { vAttentive = active; requestActiveFrame() }
    }

    /**
     * Emotional Face v1 -- PLEASED / WARM. A single deliberate expressive
     * beat -- same rise/hold/decay idiom as noticePresence(), a distinct
     * pulse and magnitude so the two never blend into each other (see
     * ScoutExpressionPriority for how ownership between them is decided
     * when both are somehow active at once). Callers decide WHEN (see
     * MainActivity's PRAISE/AFFECTION/THANKS/successful-teaching call
     * sites); this method only owns HOW it looks. Safe to call as often as
     * a caller likes -- each call simply (re)starts the hold window.
     *
     * Round 2 fix: also arms the mouth's own, separately-timed release (see
     * pleasedMouthArmed's doc comment) -- the brow pulse above starts aging
     * immediately as before, but the mouth-corner shape must not, since
     * speaking (which owns the mouth) doesn't actually begin until well
     * after this call returns.
     */
    fun pleasedBeat() = setOnUiThread {
        val now = System.currentTimeMillis()
        pleasedPulseUntilMs = now + PLEASED_HOLD_MS
        pleasedMouthArmed = true
        pleasedMouthSawSpeaking = false
        pleasedMouthArmedAtMs = now
        requestActiveFrame()
    }

    /**
     * Emotional Face v1 -- UNCERTAIN. Same fire-and-forget pulse shape as
     * pleasedBeat()/noticePresence(). Callers decide WHEN (see
     * MainActivity's DONT_KNOW / unrecognized-teaching / TinyLlama-null-
     * fallback call sites); this method only owns HOW it looks -- "I didn't
     * quite get that," never sadness, fear, or distress. Never changes what
     * text is spoken or how a reply is routed; purely an accompanying
     * facial beat.
     *
     * Round 2 fix: same mouth-arming addition as pleasedBeat() above.
     */
    fun uncertainBeat() = setOnUiThread {
        val now = System.currentTimeMillis()
        uncertainPulseUntilMs = now + UNCERTAIN_HOLD_MS
        uncertainMouthArmed = true
        uncertainMouthSawSpeaking = false
        uncertainMouthArmedAtMs = now
        requestActiveFrame()
    }

    /**
     * Full recovery reset.
     * Call when: STT/TTS crashes, app resumes from background, camera lost/regained.
     * Battery level intentionally NOT reset — it is system state, not animation state.
     */
    fun resetFace() = setOnUiThread {
        vSpeaking    = false
        vListening   = false
        vThinking    = false
        vDownloading = false
        vLookTargetX = 0f
        vLookTargetY = 0f
        vMicLevel    = 0f
        vSpeechLevel = 0f
        vVergence    = 0f

        micSmooth    = 0f
        speechSmooth = 0f

        mouthOpen   = 0f
        speechPhase = 0f
        wavePhase   = 0f

        // Speaking Mouth v1
        speechRangeImpulse     = 0f
        speechRangeEstablished = false

        lookX  = 0f; lookY  = 0f
        lookVX = 0f; lookVY = 0f
        thinkGazeY        = 0f
        thinkGazeX        = 0f
        thinkGlanceActive = false
        thinkGlanceSideX  = 0f
        nextThinkGlanceAt = 0L
        thinkEndedAt      = 0L
        thinkingHand.reset()
        vergenceSmooth = 0f

        // FIX 1: reset listening bias smoother
        listeningBiasSmooth = 0f

        lowerLidSmooth = 0f
        lowerLidExprL  = 0f
        lowerLidExprR  = 0f
        thinkLidSmooth = 0f

        blinking      = false
        blinkPhaseL   = 0f; blinkPhaseR   = 0f
        blinkLagPhase = 0f; blinkLead     = -1
        blinkSpeed    = 1.0f; blinkMaxPhase = 2.0f
        blinkL        = 0f; blinkR        = 0f
        nextBlinkAt   = 0L

        browMicroY      = 0f
        browMicroTarget = 0f
        nextBrowMicroAt = 0L

        noticePulse      = 0f
        noticePulseUntilMs = 0L

        // Emotional Face v1
        vAttentive          = false
        attentiveSmooth     = 0f
        pleasedPulse        = 0f
        pleasedPulseUntilMs = 0L
        uncertainPulse        = 0f
        uncertainPulseUntilMs = 0L
        browExpressionOwner  = ScoutExpressionLayer.NONE
        mouthExpressionOwner = ScoutExpressionLayer.NONE

        // Emotional Face v1 round 2 fix -- deferred mouth release state
        pleasedMouthArmed       = false
        pleasedMouthSawSpeaking = false
        pleasedMouthArmedAtMs   = 0L
        pleasedMouthUntilMs     = 0L
        pleasedMouthIntensity   = 0f
        uncertainMouthArmed       = false
        uncertainMouthSawSpeaking = false
        uncertainMouthArmedAtMs   = 0L
        uncertainMouthUntilMs     = 0L
        uncertainMouthIntensity   = 0f

        // Expression System v3
        pleasedSpeakingMouthIntensity   = 0f
        uncertainSpeakingMouthIntensity = 0f
        currentPose = ExpressionPose.NONE

        saccadeX = 0f; saccadeY = 0f
        saccadeTargetX = 0f; saccadeTargetY = 0f
        saccadeDecayMs = 800f; nextSaccadeAt = 0L

        idleDriftX = 0f; idleDriftY = 0f
        idleDriftTargetX = 0f; idleDriftTargetY = 0f
        nextDriftChangeAt = 0L

        focusBreathPhase = 0f

        microTremorX = 0f; microTremorY = 0f
        microTremorTargetX = 0f; microTremorTargetY = 0f
        nextMicroTremorAt = 0L
        pendingDoubleBlink = false

        faceIdleDriftX = 0f; faceIdleDriftY = 0f
        faceIdleDriftTargetX = 0f; faceIdleDriftTargetY = 0f
        nextFaceDriftAt = 0L
        headTurn = 0f; headTilt = 0f
        headTurnStep = 0f; headTiltStep = 0f
        listenAmount = 0f; thinkAmount = 0f; gazeShiftSeen = false
        vHearing = false
        body.reset()
        blinkDipY = 0f; blinkBrowRelax = 0f

        // FIX 3: reset wave gate
        waveActive = false

        lastNow  = 0L
        idleMode = false
        removeCallbacks(tickRunnable)
        requestActiveFrame()
    }

    // ======================================================
    //  THREAD MARSHALING HELPER
    // ======================================================
    private inline fun setOnUiThread(crossinline block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block()
        else post { block() }
    }

    // ======================================================
    //  VIRTUAL CANVAS  — face designed at 1920x1080
    // ======================================================
    private val VW = 1920f
    private val VH = 1080f

    // ======================================================
    //  ANIMATION STATE
    // ======================================================
    private var lastNow      = 0L
    private var micSmooth    = 0f
    private var speechSmooth = 0f

    private var lookX  = 0f
    private var lookY  = 0f
    private var lookVX = 0f
    private var lookVY = 0f

    private var blinking      = false
    private var blinkPhaseL   = 0f
    private var blinkPhaseR   = 0f
    private var blinkLagPhase = 0f
    private var blinkLead     = -1
    private var blinkSpeed    = 1.0f
    private var blinkMaxPhase = 2.0f
    private var blinkL        = 0f
    private var blinkR        = 0f
    private var nextBlinkAt   = 0L

    // Very subtle at rest
    private var lidDroopL = 0.06f + Random.nextFloat() * 0.02f
    private var lidDroopR = 0.06f + Random.nextFloat() * 0.02f
    private val lidTauL   = 1800f + Random.nextFloat() * 600f
    private val lidTauR   = 1800f + Random.nextFloat() * 600f
    private val lidTiredL = 0.54f + Random.nextFloat() * 0.08f
    private val lidTiredR = 0.54f + Random.nextFloat() * 0.08f

    private var lowerLidSmooth  = 0f   // speech/breath base lower lid, both eyes
    private var lowerLidExprL   = 0f   // expression layer, left eye (px, upward)
    private var lowerLidExprR   = 0f   // expression layer, right eye (px, upward)
    private var thinkLidSmooth  = 0f   // fast-responding right-eye droop during thinking

    private var vergenceSmooth    = 0f
    private val VERGENCE_MAX_BIAS = 18f

    // FIX 1: smooth the listening inward-bias so irises don't snap when
    // vListening flips. Replaces the old binary `if (vListening) 10f else 0f`.
    // Tau 160ms — fast enough to feel responsive, slow enough to kill the twitch.
    private var listeningBiasSmooth = 0f

    private var thinkGazeY       = 0f
    private var thinkGazeX       = 0f   // X component of thinking glance
    private var thinkGlanceActive = false
    private var thinkGlanceSideX  = 0f
    private var nextThinkGlanceAt = 0L
    private var thinkEndedAt      = 0L  // timestamp thinking stopped; drives reconnect snap

    private var browMicroY      = 0f
    private var browMicroTarget = 0f
    private var nextBrowMicroAt = 0L

    // Silent Arrival Acknowledgment v1. noticePulse is the current brow-lift
    // amount this pulse contributes, kept fully separate from browMicroY
    // above; noticePulseUntilMs is the wall-clock time the current pulse's
    // hold phase ends. 0L means no pulse has ever been requested (or the
    // last one has fully finished decaying and self-cleared) -- see
    // updateLife() for the rise/hold/decay curve. This pulse's own timing
    // and magnitude are completely unchanged by Emotional Face v1 below --
    // only WHERE its resulting value gets used in drawBrow() changed, from
    // "always subtracted directly" to "the NOTICE candidate in
    // ScoutExpressionPriority's ownership resolution," so it can no longer
    // silently stack with a higher-priority PLEASED/UNCERTAIN beat.
    private var noticePulse       = 0f
    private var noticePulseUntilMs = 0L
    private val NOTICE_PULSE_LIFT_PX = 9f   // between ambient browMicroY's ±4f range and the 20f sustained listening lift
    private val NOTICE_PULSE_HOLD_MS = 500L
    private val NOTICE_PULSE_RISE_TAU_MS = 220f
    private val NOTICE_PULSE_DECAY_TAU_MS = 480f

    // Emotional Face v1 -- ATTENTIVE, PLEASED, UNCERTAIN. Each pulse
    // (pleased/uncertain) follows the exact same rise/hold/decay idiom as
    // noticePulse above, at its own magnitude/timing so the three read as
    // clearly different events; ATTENTIVE is sustained (driven by a plain
    // boolean, smoothed like listeningBiasSmooth) rather than a pulse, since
    // it's meant to persist for as long as the caller reports genuine
    // sustained direct address, not fire once and decay.
    //
    // Expression System v3: the actual shape/amplitude constants for each
    // expression's coordinated whole-face pose (brow lift/arch, lid
    // closure, gaze, mouth) now live in ScoutExpressionPose.kt as a single
    // source of truth, consumed via currentPose (computed once per frame
    // below). What remains here is only the rise/hold/decay TIMING state
    // (this class owns every clock) and the two full-amplitude constants
    // (PLEASED_BROW_LIFT_PX/UNCERTAIN_BROW_PRIMARY_PX) still needed to
    // normalize each pulse into the 0..1 browProgress ScoutExpressionPose
    // expects.
    private var vAttentive      = false
    private var attentiveSmooth = 0f
    private val ATTENTIVE_TAU_MS = 260f

    private var pleasedPulse        = 0f
    private var pleasedPulseUntilMs = 0L
    // A deliberate positive beat -- stronger than ATTENTIVE since it's a
    // one-off event, not a sustained cue, and comfortably inside the
    // investigation's 15-30px readable range rather than near-ambient.
    // Still used both as the pulse's own target amplitude below and as the
    // normalizing denominator for browProgress in updateLife().
    private val PLEASED_BROW_LIFT_PX     = 22f
    // Expression Visibility v2: hold extended from the original 700ms --
    // the investigation found the full rise+hold+decay arc (previously
    // ~1.15s even when not suppressed) was short enough to miss even when
    // correctly rendering. Rise/decay taus are unchanged -- only the hold
    // plateau is longer, so the expression still arrives and leaves at the
    // same brisk pace, it just stays fully visible longer in between. This
    // same constant also extends pleasedMouthUntilMs's own hold window
    // below (single source of truth, no separate mouth timing edit needed).
    private val PLEASED_HOLD_MS          = 1100L
    private val PLEASED_RISE_TAU_MS      = 150f
    private val PLEASED_DECAY_TAU_MS     = 450f
    // Round 2 fix: the mouth's own independent release state -- deliberately
    // separate from pleasedPulse above, which keeps driving the brow on its
    // original immediate timing, completely unaffected by any of this. See
    // ScoutExpressionPriority.shouldReleaseDeferredMouthExpression()'s doc
    // comment for the full reasoning. pleasedMouthIntensity (0..1) is what
    // ScoutExpressionPose reads for the closed-mouth corner shape; it only
    // starts rising once the mouth is released, using the same
    // PLEASED_RISE_TAU_MS/PLEASED_DECAY_TAU_MS shape as the brow pulse for
    // a matching feel, just on its own clock.
    private var pleasedMouthArmed         = false
    private var pleasedMouthSawSpeaking   = false
    private var pleasedMouthArmedAtMs     = 0L
    private var pleasedMouthUntilMs       = 0L
    private var pleasedMouthIntensity     = 0f

    private var uncertainPulse        = 0f
    private var uncertainPulseUntilMs = 0L
    // Asymmetric -- only the LEFT eyebrow (side < 0) lifts by this amount;
    // the right eyebrow gets none of it (see ScoutExpressionPose.forOwner()
    // for exactly how). Still used both as the pulse's own target amplitude
    // below and as the normalizing denominator for browProgress in
    // updateLife().
    private val UNCERTAIN_BROW_PRIMARY_PX = 18f
    // Expression Visibility v2: hold extended from the original 550ms, same
    // reasoning as PLEASED_HOLD_MS above -- rise/decay taus unchanged. Also
    // extends uncertainMouthUntilMs's own hold window below.
    private val UNCERTAIN_HOLD_MS         = 900L
    private val UNCERTAIN_RISE_TAU_MS     = 180f
    private val UNCERTAIN_DECAY_TAU_MS    = 380f
    // Round 2 fix: same independent mouth-release state as PLEASED above.
    private var uncertainMouthArmed       = false
    private var uncertainMouthSawSpeaking = false
    private var uncertainMouthArmedAtMs   = 0L
    private var uncertainMouthUntilMs     = 0L
    private var uncertainMouthIntensity   = 0f

    // Round 2 fix: shared safety-timeout for both mouth arms above -- see
    // ScoutExpressionPriority.shouldReleaseDeferredMouthExpression()'s doc
    // comment. Comfortably longer than MainActivity's own natural-pause
    // pre-dispatch delay (220-650ms max), so it never fires for a normal
    // dispatch; only guards the unanticipated case speech never starts.
    private val MOUTH_EXPRESSION_ARM_TIMEOUT_MS = 2000L

    // Expression System v3 -- dispatch-safe SPEAKING-mouth intensity,
    // deliberately separate from pleasedMouthIntensity/uncertainMouthIntensity
    // above. Those two exist for the CLOSED-mouth corner shape, correctly
    // deferred until speaking has genuinely finished. These two instead
    // drive the OPEN/speaking-mouth outline bias (drawMouth()'s open
    // branch) and must be visible WHILE Scout is talking -- reusing the
    // same armed flags above (pleasedMouthArmed/uncertainMouthArmed), never
    // the brow pulse, so this can never be gated by a brow ownership that
    // may have already decayed away by the time a delayed TTS dispatch
    // actually starts talking. See ScoutExpressionPose.speakingMouthIntensityTarget()
    // for the exact start/stop rule.
    private var pleasedSpeakingMouthIntensity   = 0f
    private var uncertainSpeakingMouthIntensity = 0f

    private var browExpressionOwner: ScoutExpressionLayer  = ScoutExpressionLayer.NONE
    private var mouthExpressionOwner: ScoutExpressionLayer = ScoutExpressionLayer.NONE
    // Expression System v3 -- the single coordinated whole-face pose,
    // computed once per frame in updateLife() via ScoutExpressionPose.forOwner(),
    // read by drawBrow()/drawEye()/drawMouth() instead of each independently
    // re-deriving owner-gated amounts. NONE owner produces ExpressionPose.NONE
    // (all-zero) by construction -- see that class's own doc comment.
    private var currentPose: ExpressionPose = ExpressionPose.NONE

    private var speechPhase = 0f
    private var mouthOpen   = 0f
    private var wavePhase   = 0f

    // Speaking Mouth v1 -- real speech-timed mouth impulses, driven by
    // MainActivity's TTS onRangeStart() callback via speechRangePulse()
    // above. speechRangeImpulse is the current decaying impulse magnitude
    // (0..1, decayed every frame in updateLife() regardless of whether a new
    // event arrived that frame -- see SPEECH_RANGE_DECAY_TAU_MS); it is
    // never additively stacked, only boosted up to its own ceiling by each
    // new event.
    //
    // speechRangeEstablished (PR #80 review correction) is a STICKY,
    // dispatch-scoped flag, deliberately NOT time-windowed: once a real
    // onRangeStart() event has been seen for the CURRENT speaking dispatch
    // it latches true and stays true for the rest of that same dispatch, no
    // matter how long a gap opens up before the next event -- an ordinary
    // spoken pause must read as a pause (speechRangeImpulse decays toward 0,
    // closing the mouth) rather than silently falling back to the unrelated
    // synthetic animation mid-utterance. It resets to false only at a
    // genuine dispatch boundary: setSpeaking(true) (a NEW dispatch starting)
    // or here/updateLife()'s !vSpeaking branch (this dispatch ending, by any
    // of natural completion/engine error/user interruption) -- so a TTS
    // engine that never calls onRangeStart at all for a given dispatch
    // simply never sets this true, and that dispatch stays on the existing
    // synthetic animation for its entire duration, exactly as before. See
    // ScoutSpeechRangeMouth.isRangeDriven()'s own doc comment for the full
    // reasoning.
    private var speechRangeImpulse     = 0f
    private var speechRangeEstablished = false
    // Carries the mouth through long words, and notices when the engine stops reporting words
    // before he has finished talking.
    private val wordBeats = ScoutWordBeats()
    private val SPEECH_RANGE_BEAT = 0.34f
    // Character-length-to-magnitude mapping range -- deliberately similar in
    // overall scale to the existing synthetic fallback's own 0f..0.42f
    // target ceiling (see updateLife()'s speaking else-branch below), so the
    // two paths don't produce a visually jarring difference in how open the
    // mouth generally looks -- this PR is a timing fix, not a mouth-shape
    // redesign. SPEECH_RANGE_CHARS_NORMALIZER (~8 chars, roughly one short
    // word) is the range length at which the mapping saturates to its max.
    private val SPEECH_RANGE_PULSE_MIN       = 0.22f
    private val SPEECH_RANGE_PULSE_MAX       = 0.55f
    private val SPEECH_RANGE_CHARS_NORMALIZER = 8f
    // Continuous per-frame decay tau for speechRangeImpulse -- fast enough
    // that consecutive words/ranges visibly separate (typical spoken word
    // duration is a few hundred ms at Scout's configured speech rate) rather
    // than staying held open, producing a smooth fade between events instead
    // of the old fixed-period cycling. This is the ONLY mechanism that
    // returns the mouth toward rest between events now -- there is
    // deliberately no separate "gave up waiting, fall back" timer alongside
    // it (see speechRangeEstablished's own doc comment above for why).
    private val SPEECH_RANGE_DECAY_TAU_MS = 160f
    // How quickly the RENDERED mouthOpen chases speechRangeImpulse's target
    // -- deliberately close to the existing branches' own 38-42ms taus so
    // the three speaking-mouth paths (range-driven, dormant real-level,
    // synthetic fallback) all feel like the same mouth, just driven
    // differently.
    private val SPEECH_RANGE_MOUTH_TAU_MS = 45f

    private var breathPhase      = Random.nextFloat() * (2f * Math.PI).toFloat()
    private val BREATH_PERIOD_MS = 4200f
    private val BREATH_AMPLITUDE = 5f

    // Focus breathing — tiny iris oscillation only when Scout is locked onto a face,
    // saccade is quiet, and not mid-blink. Gives a living "held gaze" feel.
    // Amplitude is intentionally tiny (0.65f virtual px). Period ~3200ms.
    private var focusBreathPhase      = Random.nextFloat() * (2f * Math.PI).toFloat()
    private val FOCUS_BREATH_PERIOD_MS = 3200f
    private val FOCUS_BREATH_AMPLITUDE = 0.65f

    // Micro-tremor: sub-pixel constant random iris drift — eyes never completely still
    private var microTremorX       = 0f
    private var microTremorY       = 0f
    private var microTremorTargetX = 0f
    private var microTremorTargetY = 0f
    private var nextMicroTremorAt  = 0L

    // Double-blink: when set, nextBlinkAt fires quickly for a follow-up blink
    private var pendingDoubleBlink = false

    // Whole-face gentle drift — every feature moves together as one unit (the "alive" feel)
    private var faceIdleDriftX       = 0f
    private var faceIdleDriftY       = 0f
    private var faceIdleDriftTargetX = 0f
    private var faceIdleDriftTargetY = 0f
    private var nextFaceDriftAt      = 0L

    // Head turn — the eyes arrive first (spring physics) and the whole face turns
    // after them. headTurn is -1 (left) to 1 (right), headTilt -1 (up) to 1 (down); see ScoutHeadTurn.
    private var headTurn = 0f
    private var headTilt = 0f
    private var headTurnStep = 0f
    private var headTiltStep = 0f

    // Nods, leans, accents and glances. listenAmount/thinkAmount fade the listening and
    // thinking looks in and out, so nothing snaps when the microphone restarts.
    private val body = ScoutBodyLanguage()
    private var vHearing = false
    private var vPersonPresent = false
    private var listenAmount = 0f
    private var thinkAmount = 0f
    private var gazeShiftSeen = false

    // One small picture of a hand (made by design/thinking_hand.py). It is read in the
    // background the first time he thinks, well before it is needed; until it is there,
    // or if it cannot be read, he simply thinks without it.
    private val thinkingHand = ScoutThinkingHand()
    @Volatile private var handPicture: Bitmap? = null
    private var handLoading = false

    private fun loadHand() {
        if (handLoading) return
        handLoading = true
        Thread {
            handPicture = try {
                BitmapFactory.decodeResource(resources, R.drawable.thinking_hand)
            } catch (_: Throwable) { null }
        }.start()
    }

    // Secondary blink motion: face dips + brows relax when a blink fires
    private var blinkDipY      = 0f
    private var blinkBrowRelax = 0f

    private var saccadeX       = 0f
    private var saccadeY       = 0f
    private var saccadeTargetX = 0f
    private var saccadeTargetY = 0f
    private var nextSaccadeAt  = 0L
    private var saccadeDecayMs = 800f

    private var idleDriftX        = 0f
    private var idleDriftY        = 0f
    private var idleDriftTargetX  = 0f
    private var idleDriftTargetY  = 0f
    private var nextDriftChangeAt = 0L

    // FIX 3: hysteresis gate for the audio wave.
    // Wave turns ON  when amplitude crosses WAVE_ON_THRESHOLD  (0.30).
    // Wave turns OFF when amplitude drops below WAVE_OFF_THRESHOLD (0.12).
    // Prevents noise flickering near the threshold from toggling the bars on/off.
    private var waveActive         = false
    private val WAVE_ON_THRESHOLD  = 0.18f
    private val WAVE_OFF_THRESHOLD = 0.06f

    private var idleMode   = false
    private val idleTickMs = 120L
    // Plus the wait for the next screen refresh: about 30 frames a second. Must stay well
    // under onDraw()'s 40 ms step limit, or his movements would slow down.
    private val CALM_TICK_MS = 24L
    private val BODY_LEAN_DEGREES = 3.2f
    // During a nod the eyes stay on the person while the head moves around them.
    private val NOD_EYE_HOLD = 34f
    // Size of the hand picture in face units, and where the mouth falls in it. On a folded
    // phone's low, wide screen a little of the palm may pass the bottom edge; the owner chose
    // that so the gesture is easy to see.
    private val HAND_WIDTH  = 600f
    private val HAND_HEIGHT = 640f
    private val HAND_LEFT   = 330f
    private val HAND_TOP    = 60f
    private val HAND_RAISE  = 36f
    private val HAND_HIDE   = 60f

    // ======================================================
    //  COLORS
    // ======================================================
    private val C_FACE_BG     = Color.parseColor("#44586A")
    private val C_SOCKET      = Color.parseColor("#3C4F60")
    private val C_EYE_WHITE   = Color.parseColor("#FBFAF8")
    private val C_IRIS_CENTER = Color.parseColor("#b8d0f0")
    private val C_IRIS_MID    = Color.parseColor("#2060b8")
    private val C_IRIS_OUTER  = Color.parseColor("#0a2a6e")
    private val C_IRIS_LIMBUS = Color.parseColor("#060c20")
    private val C_PUPIL       = Color.parseColor("#060408")
    private val C_BROW        = Color.parseColor("#101624")
    private val C_MOUTH_LINE  = Color.parseColor("#101624")
    private val C_MOUTH_DARK  = Color.parseColor("#1A1420")
    private val C_TONGUE      = Color.parseColor("#C4615C")
    private val C_LID_SHADE   = Color.parseColor("#384A5A")
    private val C_LID_BG      = Color.parseColor("#44586A")

    // ======================================================
    //  PAINTS — allocated once, never inside draw calls
    // ======================================================
    private val pBgFull = Paint().apply {
        color = C_FACE_BG
        style = Paint.Style.FILL
    }
    private val pSocket = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_SOCKET
        style = Paint.Style.FILL
    }
    private val pSocketShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_SOCKET
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(22f, BlurMaskFilter.Blur.NORMAL)
    }
    private val pSocketRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(16, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeWidth = 20f
        maskFilter = BlurMaskFilter(16f, BlurMaskFilter.Blur.NORMAL)
    }
    private val pBrowRidgeShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val pWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_EYE_WHITE
        style = Paint.Style.FILL
    }
    private val pScleraSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pUpperShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(150, 20, 27, 38)
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    private val pTopArc = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(200, 12, 14, 18)
        style = Paint.Style.STROKE
        strokeWidth = 9f
        strokeCap = Paint.Cap.ROUND
    }
    private val pLid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_LID_BG
        style = Paint.Style.FILL
    }
    private val irisBasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pSpoke        = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pLimbus       = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pPupil        = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_PUPIL
        style = Paint.Style.FILL
    }
    private val pPupilDepth = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pHighlight  = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val pBrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_BROW
        style = Paint.Style.STROKE
        strokeWidth = 17f
        strokeCap = Paint.Cap.ROUND
    }
    private val pMouthFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_MOUTH_DARK
        style = Paint.Style.FILL
    }
    private val pMouthLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_MOUTH_LINE
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
    }
    private val pHand = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val pTongue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = C_TONGUE
        style = Paint.Style.FILL
    }
    private val pDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
        maskFilter = BlurMaskFilter(3f, BlurMaskFilter.Blur.SOLID)
    }
    private val pWaveGlowDiamond = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00FFD0")
        style = Paint.Style.FILL
        alpha = 70
        maskFilter = BlurMaskFilter(14f, BlurMaskFilter.Blur.NORMAL)
    }
    private val pWaveCore = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    // FIX 4: paint for the idle listening dots (3 teal pulses when quiet)
    private val pIdleDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#00FFD0")
        style = Paint.Style.FILL
    }

    // 3-D depth: gradient lid, lash-line shadow, lower-lid rim light, socket AO
    // Lower-lid lift is authored in small pixel steps (see ScoutExpressionPose);
    // scaled here so the cheeks visibly rise with a smile.
    private val LOWER_LID_GAIN = 1.3f

    private val pLidGrad = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val pLashLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 9f
        strokeCap = Paint.Cap.ROUND
        maskFilter = BlurMaskFilter(1.5f, BlurMaskFilter.Blur.NORMAL)
    }
    private val pLowerLidRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.5f
        strokeCap = Paint.Cap.ROUND
    }
    private val pSocketAO = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    // ======================================================
    //  REUSABLE GEOMETRY — allocated once, never inside draw
    // ======================================================
    private val tmpRect         = RectF()
    private val tmpPath         = Path()
    private val wavePath        = Path()
    private val tmpLeftSocket   = RectF()
    private val tmpRightSocket  = RectF()
    private val tmpLeftEye      = RectF()
    private val tmpRightEye     = RectF()
    private val tmpLidRect      = RectF()
    private val tmpTopArcRect   = RectF()
    private val tmpTongueRect   = RectF()
    private val tmpParallaxRect = RectF()

    private class EyeGeom {
        val socketRect = RectF()
        val eyeRect    = RectF()
        var cx         = 0f
        var cy         = 0f
    }
    private val leftGeom  = EyeGeom()
    private val rightGeom = EyeGeom()

    // ======================================================
    //  onDraw
    // ======================================================
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val now  = System.currentTimeMillis()
        val dtMs = if (lastNow == 0L) 16f else (now - lastNow).coerceIn(1L, 40L).toFloat()
        lastNow  = now

        updateLife(dtMs, now)

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), pBgFull)

        val sx = width  / VW
        val sy = height / VH
        val s  = min(sx, sy)
        val ox = (width  - VW * s) * 0.5f
        val oy = (height - VH * s) * 0.5f

        canvas.save()
        canvas.translate(ox, oy)
        canvas.scale(s, s)

        drawFace(canvas, now)

        canvas.restore()
        scheduleNextFrame(now)
    }

    // ======================================================
    //  DRAW FACE
    // ======================================================
    private fun drawFace(c: Canvas, now: Long) {
        val breathOffset  = sin(breathPhase) * BREATH_AMPLITUDE
        val breathOffsetX = sin(breathPhase * 0.618f + 1.1f) * 1.5f  // gentle X sway on a different phase
        val faceCy = VH * 0.46f + breathOffset  + faceIdleDriftY + blinkDipY
        val faceCx = VW * 0.50f + breathOffsetX + faceIdleDriftX

        val eyeW      = 474f
        val eyeH      = 394f
        val eyeSep    = 332f
        val socketPad = 24f

        val leftCx  = faceCx - eyeSep
        val rightCx = faceCx + eyeSep

        tmpLeftSocket.set(
            leftCx - eyeW * 0.5f - socketPad,
            faceCy - eyeH * 0.5f - socketPad * 1.3f,
            leftCx + eyeW * 0.5f + socketPad,
            faceCy + eyeH * 0.5f + socketPad * 0.5f
        )
        tmpRightSocket.set(
            rightCx - eyeW * 0.5f - socketPad,
            faceCy - eyeH * 0.5f - socketPad * 1.3f,
            rightCx + eyeW * 0.5f + socketPad,
            faceCy + eyeH * 0.5f + socketPad * 0.5f
        )
        tmpLeftEye.set(
            leftCx - eyeW * 0.5f,
            faceCy - eyeH * 0.5f,
            leftCx + eyeW * 0.5f,
            faceCy + eyeH * 0.5f
        )
        tmpRightEye.set(
            rightCx - eyeW * 0.5f,
            faceCy - eyeH * 0.5f,
            rightCx + eyeW * 0.5f,
            faceCy + eyeH * 0.5f
        )

        leftGeom.socketRect.set(tmpLeftSocket)
        leftGeom.eyeRect.set(tmpLeftEye)
        leftGeom.cx = leftCx
        leftGeom.cy = faceCy

        rightGeom.socketRect.set(tmpRightSocket)
        rightGeom.eyeRect.set(tmpRightEye)
        rightGeom.cx = rightCx
        rightGeom.cy = faceCy

        // Per-eye lower lid: base (speech/breath) + expression layer + blink rise
        val lowerL = (lowerLidSmooth + lowerLidExprL * 3f + blinkL * 6f).coerceIn(0f, 28f)
        val lowerR = (lowerLidSmooth + lowerLidExprR * 3f + blinkR * 6f).coerceIn(0f, 28f)
        // Expression System v3 -- per-eye upper-lid closure delta, read
        // directly from currentPose (computed once in updateLife()). No
        // longer a single shared value: UNCERTAIN's one-sided narrowing
        // needs the two eyes to differ, which a shared value couldn't
        // express. ExpressionPose.NONE (THINKING, or nothing active) means
        // both are exactly 0f, same as today.
        val tiltLid = ScoutHeadTurn.tiltLid(headTilt)
        c.save()
        c.rotate(headTurn * ScoutHeadTurn.MAX_LEAN_DEGREES + body.lean * BODY_LEAN_DEGREES, faceCx, faceCy)
        turned(c, faceCx, faceCy, -eyeSep) {
            drawEye(c, leftGeom, blinkL, lidDroopL + tiltLid, lowerL, now, currentPose.upperLidClosureDeltaL)
            drawBrow(c, leftGeom, side = -1)
        }
        turned(c, faceCx, faceCy, eyeSep) {
            drawEye(c, rightGeom, blinkR, lidDroopR + thinkLidSmooth + tiltLid, lowerR, now, currentPose.upperLidClosureDeltaR)
            drawBrow(c, rightGeom, side = 1)
        }
        turned(c, faceCx, faceCy, 0f, ScoutHeadTurn.MOUTH_FORWARD, ScoutHeadTurn.MOUTH_TILT_FORWARD) {
            drawMouth(c, faceCx, faceCy + 282f)
            drawThinkingHand(c, faceCx, faceCy + 282f)
        }
        c.restore()
        drawStatusDot(c, now)
    }

    // Draws one feature where it belongs once the head has turned.
    private inline fun turned(c: Canvas, faceCx: Float, faceCy: Float, offset: Float, forward: Float = 1f, tiltForward: Float = 1f, draw: () -> Unit) {
        c.save()
        c.translate(faceCx + ScoutHeadTurn.offsetAfter(offset, headTurn, forward), faceCy + ScoutHeadTurn.tiltShift(headTilt + body.nod, tiltForward))
        c.scale(ScoutHeadTurn.widthAfter(offset, headTurn), ScoutHeadTurn.sizeAfter(offset, headTurn))
        c.translate(-(faceCx + offset), -faceCy)
        draw()
        c.restore()
    }

    // ======================================================
    //  EYE
    // ======================================================
    private fun drawEye(c: Canvas, eye: EyeGeom, blinkAmount: Float,
                        lidDroop: Float, lowerLid: Float, now: Long,
                        closureDelta: Float = 0f) {

        val pxSocket = lookX * 0.03f
        val pySocket = lookY * 0.03f
        val pxWhite  = lookX * 0.07f
        val pyWhite  = lookY * 0.07f

        tmpParallaxRect.set(
            eye.socketRect.left + pxSocket,
            eye.socketRect.top + pySocket,
            eye.socketRect.right + pxSocket,
            eye.socketRect.bottom + pySocket
        )
        c.drawOval(tmpParallaxRect, pSocketShadow)
        c.drawOval(tmpParallaxRect, pSocket)

        pBrowRidgeShadow.shader = LinearGradient(
            tmpParallaxRect.centerX(),
            tmpParallaxRect.top,
            tmpParallaxRect.centerX(),
            tmpParallaxRect.top + tmpParallaxRect.height() * 0.45f,
            intArrayOf(Color.argb(36, 5, 8, 15), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(tmpParallaxRect, pBrowRidgeShadow)
        pBrowRidgeShadow.shader = null

        c.drawOval(tmpParallaxRect, pSocketRim)

        tmpParallaxRect.set(
            eye.eyeRect.left + pxWhite,
            eye.eyeRect.top + pyWhite,
            eye.eyeRect.right + pxWhite,
            eye.eyeRect.bottom + pyWhite
        )

        c.save()
        tmpPath.reset()
        tmpPath.addOval(tmpParallaxRect, Path.Direction.CW)
        c.clipPath(tmpPath)

        c.drawOval(tmpParallaxRect, pWhite)

        pScleraSheen.shader = RadialGradient(
            tmpParallaxRect.centerX(),
            tmpParallaxRect.top + tmpParallaxRect.height() * 0.18f,
            tmpParallaxRect.width() * 0.55f,
            intArrayOf(Color.argb(55, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(tmpParallaxRect, pScleraSheen)
        pScleraSheen.shader = null

        // Ambient occlusion ring: darkens sclera perimeter → socket-wall shadow, eye looks recessed
        pSocketAO.shader = RadialGradient(
            tmpParallaxRect.centerX(),
            tmpParallaxRect.centerY() - tmpParallaxRect.height() * 0.06f,
            tmpParallaxRect.width() * 0.56f,
            intArrayOf(Color.TRANSPARENT, Color.argb(34, 20, 30, 50)),
            floatArrayOf(0.40f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(tmpParallaxRect, pSocketAO)
        pSocketAO.shader = null

        val irisR  = min(eye.eyeRect.width(), eye.eyeRect.height()) * 0.34f
        val isLeft = eye.cx < VW * 0.5f
        val sign   = if (isLeft) 1f else -1f

        val vergenceAdd = vergenceSmooth * VERGENCE_MAX_BIAS
// Tiny inward pull only. This prevents the "cross-eyed" center pull from stealing left travel.
        val inwardBias = sign * (2f + listeningBiasSmooth * 0.18f + vergenceAdd * 0.18f)

// Focus breathing — tiny sine applied only when Scout is locked on a face,
// saccade has settled, and eyes are not mid-blink.
        val saccadeQuiet = abs(saccadeX) < 0.35f && abs(saccadeY) < 0.35f
        val lockedOn = (abs(vLookTargetX) > 1f || abs(vLookTargetY) > 1f) &&
                !blinking && saccadeQuiet
        val focusBreath = if (lockedOn) {
            sin(focusBreathPhase.toDouble()).toFloat() * FOCUS_BREATH_AMPLITUDE
        } else 0f

// Wider, more obvious travel.
// Slightly wider X travel, a little more visible Y travel.
        // Expression System v3 -- UNCERTAIN's brief glance overlay,
        // gazeOffsetX/Y, is added here, at draw time, AFTER lookX/lookY are
        // fully resolved (whether by real-person tracking, THINKING's own
        // glance, or vSpeaking's forced-center lerp in updateLife() -- see
        // that block for why this could not be added upstream: targetX/Y
        // are forced to 0f while vSpeaking, which would silently discard
        // anything added there). Zero for every owner but UNCERTAIN, so
        // this is a true no-op the rest of the time. Precedent for this
        // exact technique: thinkGazeY is already added the same way, one
        // line below.
        val irisCx = eye.cx + inwardBias + lookX * 1.10f + saccadeX + focusBreath + microTremorX + currentPose.gazeOffsetX
        val irisCy = eye.cy + lookY * 0.88f + saccadeY + thinkGazeY - body.nod * NOD_EYE_HOLD + focusBreath * 0.35f + microTremorY + currentPose.gazeOffsetY

        drawIris(c, irisCx, irisCy, irisR, lookX, lookY)

        pUpperShadow.shader = LinearGradient(
            eye.cx,
            tmpParallaxRect.top,
            eye.cx,
            tmpParallaxRect.top + tmpParallaxRect.height() * 0.38f,
            intArrayOf(Color.argb(88, 24, 34, 50), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawOval(tmpParallaxRect, pUpperShadow)
        pUpperShadow.shader = null

        // Expression System v3 -- blink is authoritative. closureDelta is
        // scaled toward zero as blinkAmount rises, reaching exactly zero
        // influence at full closure, regardless of its sign or magnitude --
        // see ScoutExpressionPose.eyeClosure()'s own doc comment. blinkAmount
        // here is always THIS eye's own blinkL/blinkR (drawEye() is already
        // called once per eye with its own value), so a staggered/asymmetric
        // blink composes correctly per eye with no extra state.
        val b = ScoutExpressionPose.eyeClosure(blinkAmount, lidDroop, closureDelta)
        // Curved lids. The lid edge is an arc through both eye corners, so it
        // follows the eyeball: arched while open, flat at half-closed, and
        // resting exactly on the lower edge at b = 1 (a complete blink).
        val eyeMidY = tmpParallaxRect.centerY()
        if (b > 0.01f) {
            val lidEdgeY = tmpParallaxRect.top + tmpParallaxRect.height() * b
            buildLidPath(lidEdgeY - eyeMidY, upper = true)
            pLidGrad.shader = LinearGradient(
                eye.cx, tmpParallaxRect.top,
                eye.cx, lidEdgeY.coerceAtLeast(tmpParallaxRect.top + 2f),
                intArrayOf(C_LID_BG, C_LID_BG, C_LID_SHADE),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
            c.drawPath(tmpPath, pLidGrad)
            pLidGrad.shader = null
        }

        // Lower lid rises as a curve too -- this is what makes a smile reach the eyes.
        if (lowerLid > 0.5f) {
            val lift = lowerLid * LOWER_LID_GAIN
            buildLidPath(tmpParallaxRect.height() * 0.5f - lift, upper = false)
            c.drawPath(tmpPath, pLid)
        }
        if (b > 0.01f) {
            // Never drawn below the risen lower lid, so shut eyes meet in one clean curve.
            val lashOffset = (tmpParallaxRect.height() * (b - 0.5f))
                .coerceAtMost(tmpParallaxRect.height() * 0.5f - lowerLid * LOWER_LID_GAIN - 6f)
            pLashLine.color = Color.argb((90 + b * 150).toInt().coerceIn(0, 240), 16, 22, 36)
            drawLidEdge(c, lashOffset, pLashLine)
        }

        // Lower lid rim: subtle cool-light arc — lower lid catching ambient light
        val rimAlpha = ((1f - b) * 48f).toInt().coerceIn(0, 48)
        if (rimAlpha > 4) {
            pLowerLidRim.shader = LinearGradient(
                tmpParallaxRect.left, tmpParallaxRect.bottom - 4f,
                tmpParallaxRect.right, tmpParallaxRect.bottom - 4f,
                intArrayOf(Color.TRANSPARENT, Color.argb(rimAlpha, 185, 215, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            tmpLidRect.set(
                tmpParallaxRect.left,
                tmpParallaxRect.centerY(),
                tmpParallaxRect.right,
                tmpParallaxRect.bottom + 6f
            )
            c.drawArc(tmpLidRect, 0f, 180f, false, pLowerLidRim)
            pLowerLidRim.shader = null
        }

        c.restore()

        // The eye's outline belongs to the open eye; it fades as the lids meet.
        val outline = 1f - ((b - 0.55f) / 0.35f).coerceIn(0f, 1f)
        pRing.alpha   = (150 * outline).toInt()
        pTopArc.alpha = (200 * outline).toInt()
        c.drawOval(eye.eyeRect, pRing)
        tmpTopArcRect.set(
            eye.eyeRect.left - 6f,
            eye.eyeRect.top - 6f,
            eye.eyeRect.right + 6f,
            eye.eyeRect.bottom + 6f
        )
        c.drawArc(tmpTopArcRect, 200f, 140f, false, pTopArc)
    }

    // ======================================================
    //  IRIS
    // ======================================================
    // Fills tmpPath with the skin between the eye's outer edge and a lid edge that
    // passes through both eye corners. [edgeOffset] is the lid edge's distance from
    // the eye's middle, measured at the centre (negative = above the middle).
    private fun buildLidPath(edgeOffset: Float, upper: Boolean) {
        val r = tmpParallaxRect
        val outerY = if (upper) r.top - 10f else r.bottom + 10f
        tmpPath.reset()
        tmpPath.moveTo(r.left - 6f, r.centerY())
        tmpPath.lineTo(r.left - 6f, outerY)
        tmpPath.lineTo(r.right + 6f, outerY)
        tmpPath.lineTo(r.right + 6f, r.centerY())
        val ry = abs(edgeOffset).coerceAtLeast(1f)
        tmpLidRect.set(r.left - 6f, r.centerY() - ry, r.right + 6f, r.centerY() + ry)
        tmpPath.arcTo(tmpLidRect, 0f, if (edgeOffset >= 0f) 180f else -180f)
        tmpPath.close()
    }

    private fun drawLidEdge(c: Canvas, edgeOffset: Float, paint: Paint) {
        val r = tmpParallaxRect
        val ry = abs(edgeOffset).coerceAtLeast(1f)
        tmpLidRect.set(r.left, r.centerY() - ry, r.right, r.centerY() + ry)
        c.drawArc(tmpLidRect, 0f, if (edgeOffset >= 0f) 180f else -180f, false, paint)
    }

    private fun drawIris(c: Canvas, cx: Float, cy: Float, r: Float,
                         gazeLX: Float, gazeLY: Float) {

        val lightBiasX = -gazeLX * 0.04f
        val lightBiasY = -gazeLY * 0.04f
        irisBasePaint.shader = RadialGradient(
            cx + lightBiasX, cy + lightBiasY, r,
            intArrayOf(C_IRIS_CENTER, C_IRIS_MID, C_IRIS_OUTER, C_IRIS_LIMBUS),
            floatArrayOf(0f, 0.30f, 0.75f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, irisBasePaint)
        irisBasePaint.shader = null

        val spokeCount = 28
        for (i in 0 until spokeCount) {
            val startAngle = i * (360f / spokeCount)
            val sweep      = (360f / spokeCount) * 0.58f
            pSpoke.color   = if (i % 2 == 0) {
                Color.argb(55, 180, 210, 255)
            } else {
                Color.argb(30, 10, 30, 80)
            }
            tmpPath.reset()
            tmpPath.moveTo(cx, cy)
            tmpRect.set(cx - r * 0.96f, cy - r * 0.96f, cx + r * 0.96f, cy + r * 0.96f)
            tmpPath.arcTo(tmpRect, startAngle, sweep)
            tmpPath.close()
            c.drawPath(tmpPath, pSpoke)
        }

        pLimbus.shader = RadialGradient(
            cx, cy, r,
            intArrayOf(Color.TRANSPARENT, Color.argb(200, 4, 8, 20)),
            floatArrayOf(0.68f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, r, pLimbus)
        pLimbus.shader = null

        val pupilR = r * 0.44f
        c.drawCircle(cx, cy, pupilR, pPupil)

        pPupilDepth.shader = RadialGradient(
            cx, cy, pupilR,
            intArrayOf(Color.argb(50, 60, 80, 120), Color.TRANSPARENT),
            floatArrayOf(0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(cx, cy, pupilR, pPupilDepth)
        pPupilDepth.shader = null

        val h1R = r * 0.40f
        val h1x = cx - r * 0.22f - gazeLX * 0.06f
        val h1y = cy - r * 0.26f - gazeLY * 0.06f
        pHighlight.shader = RadialGradient(
            h1x, h1y, h1R,
            intArrayOf(
                Color.argb(240, 255, 255, 255),
                Color.argb(100, 255, 255, 255),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.38f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(h1x, h1y, h1R, pHighlight)

        val h2R = r * 0.15f
        val h2x = cx + r * 0.30f
        val h2y = cy + r * 0.24f
        pHighlight.shader = RadialGradient(
            h2x, h2y, h2R,
            intArrayOf(Color.argb(200, 255, 255, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(h2x, h2y, h2R, pHighlight)

        pHighlight.shader = null
    }

    // ======================================================
    //  EYEBROW
    // ======================================================
    private fun drawBrow(c: Canvas, eye: EyeGeom, side: Int) {

        val listeningLift = listenAmount * 20f + body.brow
        val browAsym = if (side < 0) 30f else 4f
        val thinkingLift = if (side > 0) {
            thinkAmount * (38f + sin(System.currentTimeMillis() / 900.0).toFloat() * 3f)
        } else 0f
        val tiredDrop     = if (vBatteryPct < 20) 8f else 0f

        val speechBrowLift = (speechSmooth * 6f).coerceIn(0f, 6f)

        // Expression System v3: NOTICE keeps its own separate, unmodified
        // pulse -- it's deliberately outside ExpressionPose's scope (see
        // that class's own doc comment; only ATTENTIVE/PLEASED/UNCERTAIN
        // are coordinated poses). Everything else here reads the single
        // pose computed once per frame in updateLife() via
        // ScoutExpressionPose.forOwner(), replacing this function's own
        // independent per-owner re-derivation of lift/arch/tilt.
        // browLiftL/R are already asymmetric where the design calls for it
        // (UNCERTAIN: left only, right exactly 0f) -- no side-based `when`
        // needed here beyond picking which of the pose's own L/R fields
        // this call is drawing.
        val browLiftForSide = if (browExpressionOwner == ScoutExpressionLayer.NOTICE) {
            noticePulse
        } else if (side < 0) {
            currentPose.browLiftL
        } else {
            currentPose.browLiftR
        }
        // browArchOuterL/R unifies what v2 called attentiveArch (symmetric,
        // both sides) and uncertainTilt (left-only) into one per-side
        // concept -- both are "this brow's outer endpoint arch/tilt," just
        // applied at the same y1/y2 slot below as before.
        val browArchOuter = if (side < 0) currentPose.browArchOuterL else currentPose.browArchOuterR

        // Silent Arrival Acknowledgment v1 (folded into browLiftForSide
        // above when NOTICE owns the layer, unchanged from v2): applied
        // symmetrically to both brows -- a clean, even lift reads as
        // "noticed/interested," not "curious" or "surprised." Subtracted
        // the same way listeningLift/thinkingLift are, since this
        // coordinate system is Y-down (raising a brow means decreasing
        // browCy).
        val browCy = eye.socketRect.top - 38f - listeningLift - thinkingLift + tiredDrop +
                browMicroY + blinkBrowRelax - speechBrowLift - browLiftForSide

        val bw   = eye.eyeRect.width() * 0.40f
        val tilt = 22f
        val x1   = eye.cx - bw
        val x2   = eye.cx + bw

        // Curious look: inner edges raise slightly, outer edges relax → questioning arch
        val thinkInward = thinkAmount * if (side < 0) 2f else -2f
        val thinkInnerLift = if (side < 0) thinkAmount * 6f else 0f

        // thinkTilt < 0 on right brow: inner end (x1) goes UP → curious arch
        val thinkTilt = if (side > 0) thinkAmount * -18f else 0f

        val y1: Float
        val y2: Float
        if (side < 0) {
            // y1 is this (left) brow's OUTER end -- browArchOuter carries
            // ATTENTIVE's symmetric arch or UNCERTAIN's left-only tilt,
            // whichever owns the layer this frame.
            y1 = browCy + tilt * 0.5f - browArchOuter
            y2 = browCy - tilt * 0.5f - thinkInnerLift  // inner edge of left brow rises when curious
        } else {
            y1 = browCy - tilt * 0.5f + thinkTilt  // inner end of right brow rises (thinkTilt = -10f)
            // y2 is this (right) brow's OUTER end -- browArchOuter applies
            // here to match the left brow's own outer-end contribution
            // above (ATTENTIVE only -- UNCERTAIN's own browArchOuterR is
            // already 0f, so this is a true no-op for that expression).
            y2 = browCy + tilt * 0.5f - browArchOuter
        }

        val midX = eye.cx + thinkInward
        // currentPose.browArchMid bows the curve's shared control point
        // further up (PLEASED only) -- independent of side, applies
        // identically whichever brow this call is drawing.
        val midY = (y1 + y2) * 0.5f - 28f - currentPose.browArchMid

        tmpPath.reset()
        tmpPath.moveTo(x1, y1)
        tmpPath.quadTo(midX, midY, x2, y2)
// subtle shadow under brow (depth)
        pBrowRidgeShadow.shader = LinearGradient(
            eye.cx,
            browCy,
            eye.cx,
            browCy + 28f,
            intArrayOf(Color.argb(120, 20, 35, 48), Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawPath(tmpPath, pBrowRidgeShadow)
        pBrowRidgeShadow.shader = null

// actual brow line
        c.drawPath(tmpPath, pBrow)
    }

    // ======================================================
    //  MOUTH
    // ======================================================
    // One mouth shape for everything. Closed, it is a single warm smile curve; as
    // it opens, the lower lip drops away from that same curve, so talking reads as
    // talking *while smiling* and never pops between two different mouths.
    private fun drawThinkingHand(c: Canvas, mouthX: Float, mouthY: Float) {
        if (!thinkingHand.isVisible) return
        val picture = handPicture ?: return
        // From just below the real bottom edge, which is lower on a nearly square screen.
        val scale = min(width / VW, height / VH)
        val screenBottom = VH * 0.5f + height * 0.5f / scale
        val y = mouthY - HAND_RAISE + (screenBottom - mouthY + HAND_HIDE) * (1f - thinkingHand.up)
        c.save()
        c.translate(mouthX, y)
        if (thinkingHand.mirrored) c.scale(-1f, 1f)
        tmpRect.set(-HAND_LEFT, -HAND_TOP, HAND_WIDTH - HAND_LEFT, HAND_HEIGHT - HAND_TOP)
        c.drawBitmap(picture, null, tmpRect, pHand)
        c.restore()
    }

    private fun drawMouth(c: Canvas, cx: Float, cy: Float) {
        val open = mouthOpen.coerceIn(0f, 1f)
        val pleased   = mouthExpressionOwner == ScoutExpressionLayer.PLEASED
        val uncertain = mouthExpressionOwner == ScoutExpressionLayer.UNCERTAIN

        // + raises a corner, - drops it.
        // Thinking: a small, nearly level mouth drawn a little to the side he glances to.
        val ponder = thinkAmount * (1f - open)
        val side = if (thinkGazeX < 0f) -1f else 1f
        val cornerL = when {
            uncertain -> -currentPose.mouthCornerL
            pleased   -> currentPose.mouthCornerL
            else      -> 0f
        } + currentPose.mouthOpenBiasL
        val cornerR = when {
            uncertain -> -currentPose.mouthCornerR
            pleased   -> currentPose.mouthCornerR
            else      -> 0f
        } + currentPose.mouthOpenBiasR + ponder * 7f

        // A smile widens and deepens the curve; uncertainty flattens it.
        val smile = if (uncertain) 0f else (cornerL + cornerR) * 0.5f
        val halfW = (96f - 22f * thinkAmount) + smile * 2.4f - 6f * open
        val restDepth = 34f - 18f * thinkAmount - 9f * ponder
        val depth = (restDepth + smile * 1.5f - if (uncertain) currentPose.mouthCornerL * 2f else 0f)
            .coerceAtLeast(6f)

        val shift  = side * 12f * ponder * min(1f, abs(thinkGazeX) / 20f)
        val leftX  = cx - halfW + shift
        val rightX = cx + halfW + shift
        val leftY  = cy - depth * 0.5f - cornerL
        val rightY = cy - depth * 0.5f - cornerR
        val curveY = cy + depth * 0.5f

        tmpPath.reset()
        tmpPath.moveTo(leftX, leftY)
        if (open <= 0.04f) {
            // quadTo reaches only halfway to its control point, hence the doubled depth.
            tmpPath.quadTo(cx + shift * 2f, curveY + depth, rightX, rightY)
            pMouthLine.strokeWidth = 12f
            c.drawPath(tmpPath, pMouthLine)
            return
        }

        val upperCtrlY = curveY + depth * (1f - 1.1f * open)
        val lowerCtrlY = curveY + depth + 190f * open
        tmpPath.quadTo(cx, upperCtrlY, rightX, rightY)
        tmpPath.cubicTo(
            rightX - halfW * 0.12f, (rightY + lowerCtrlY) * 0.5f,
            cx + halfW * 0.55f, (lowerCtrlY + curveY) * 0.5f + 24f * open,
            cx, (lowerCtrlY + curveY) * 0.5f + 24f * open
        )
        tmpPath.cubicTo(
            cx - halfW * 0.55f, (lowerCtrlY + curveY) * 0.5f + 24f * open,
            leftX + halfW * 0.12f, (leftY + lowerCtrlY) * 0.5f,
            leftX, leftY
        )
        tmpPath.close()
        c.drawPath(tmpPath, pMouthFill)

        if (open > 0.22f) {
            val bottomY = (lowerCtrlY + curveY) * 0.5f + 24f * open
            val tongueH = 62f * open
            c.save()
            c.clipPath(tmpPath)
            tmpTongueRect.set(cx - halfW * 0.56f, bottomY - tongueH, cx + halfW * 0.56f, bottomY + tongueH * 0.9f)
            c.drawOval(tmpTongueRect, pTongue)
            c.restore()
        }
        pMouthLine.strokeWidth = 12f
        c.drawPath(tmpPath, pMouthLine)
    }

    private fun drawStatusDot(c: Canvas, now: Long) {
        val x = 34f
        val y = 34f

        val pulse    = ((sin((now % 6000L) / 6000f * (2f * Math.PI).toFloat()) + 1f) * 0.5f)
        val dotAlpha = when {
            vDownloading || vSpeaking || vListening || vThinking -> 255
            else -> (110 + pulse * 90).roundToInt()
        }
        val dotR = when {
            vDownloading -> 11f
            vSpeaking    -> 10f
            else         -> 8.5f
        }
        pDot.alpha = dotAlpha
        c.drawCircle(x, y, dotR, pDot)

        if (vListening || vSpeaking) {
            val baseX     = x + 30f
            val baseY     = y
            val amplitude = if (vSpeaking) speechSmooth else micSmooth

            if (waveActive) {
                // ── Active signal: draw wave bars ────────────────────────────
                // FIX 3 continued: calmer bars.
                // Max height 68px → 52px. Sine contribution 28px → 18px.
                // Bars stay small and readable rather than spiking on minor noise.
                val bars    = 22
                val spacing = 12f
                wavePhase  += 0.08f

                for (i in 0 until bars) {
                    val centreWeight = 1f - abs(i - bars * 0.5f) / (bars * 0.5f)
                    val sine = (sin((wavePhase + i * 0.45f).toDouble()) * 0.5 + 0.5).toFloat()
                    val hh   = ((6f + sine * 18f + amplitude * 30f) *
                            (0.5f + centreWeight * 0.5f)).coerceIn(4f, 52f)

                    val cxBar = baseX + i * spacing
                    val top   = baseY - hh
                    val bot   = baseY + hh
                    val hw    = (hh * 0.22f).coerceIn(2.5f, 7f)

                    wavePath.reset()
                    wavePath.moveTo(cxBar, top)
                    wavePath.lineTo(cxBar + hw, baseY)
                    wavePath.lineTo(cxBar, bot)
                    wavePath.lineTo(cxBar - hw, baseY)
                    wavePath.close()

                    c.drawPath(wavePath, pWaveGlowDiamond)

                    pWaveCore.shader = LinearGradient(
                        cxBar, top, cxBar, bot,
                        intArrayOf(
                            Color.argb(180, 180, 255, 240),
                            Color.argb(255, 0, 255, 200),
                            Color.argb(255, 0, 220, 160),
                            Color.argb(180, 180, 255, 240)
                        ),
                        floatArrayOf(0f, 0.35f, 0.65f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    c.drawPath(wavePath, pWaveCore)
                    pWaveCore.shader = null
                }

            } else if (vListening) {
                // FIX 4: idle listening indicator — 3 teal dots that pulse in sequence.
                // Shown whenever vListening is true but the mic is quiet.
                // Each dot is offset by 1/3 of the cycle so they chase left-to-right.
                val dotSpacing  = 18f
                val dotRadius   = 5f
                val phasePeriod = 1800f   // ms for one full pulse cycle
                for (i in 0 until 3) {
                    val phaseOffset = i * (phasePeriod / 3f)
                    val t           = ((now + phaseOffset) % phasePeriod.toLong()) / phasePeriod
                    // Sine mapped 0..1 → alpha range 90..255
                    val brightness  = (sin(t * 2.0 * Math.PI).toFloat() * 0.5f + 0.5f)
                    val alpha       = (90 + brightness * 165).roundToInt().coerceIn(0, 255)
                    val dotCx       = baseX + i * dotSpacing + dotRadius
                    pIdleDot.alpha  = alpha
                    c.drawCircle(dotCx, baseY, dotRadius, pIdleDot)
                }
            }
        }
    }

    // ======================================================
    //  LIFE UPDATE — runs every frame, zero allocations
    // ======================================================
    private fun updateLife(dtMs: Float, now: Long) {

        // FIX 3: asymmetric mic smoothing.
        // Slow attack (tau 220ms) — quiet noise spikes don't rush up to the on-threshold.
        // Fast decay  (tau 90ms)  — wave drops quickly when room goes quiet again.
        val micTarget = vMicLevel
        val micTau    = if (micTarget > micSmooth) 220f else 90f
        micSmooth    += (micTarget - micSmooth) * smoothAlpha(dtMs, micTau)

        speechSmooth += (vSpeechLevel - speechSmooth) * smoothAlpha(dtMs, 55f)

        // FIX 3: hysteresis gate.
        val amplitude = if (vSpeaking) speechSmooth else micSmooth
        if (!waveActive && amplitude > WAVE_ON_THRESHOLD)  waveActive = true
        if ( waveActive && amplitude < WAVE_OFF_THRESHOLD) waveActive = false

        // FIX 1: smooth the listening inward-bias.
        // Target is 10f while vListening, 0f otherwise. Tau 160ms.
        val listeningBiasTarget = if (vListening) 10f else 0f
        listeningBiasSmooth += (listeningBiasTarget - listeningBiasSmooth) *
                smoothAlpha(dtMs, 160f)

        breathPhase += dtMs / BREATH_PERIOD_MS * (2f * Math.PI).toFloat()
        if (breathPhase > (2f * Math.PI).toFloat()) {
            breathPhase -= (2f * Math.PI).toFloat()
        }

        // Focus breathing phase — always advances; gating happens in drawEye.
        focusBreathPhase += dtMs / FOCUS_BREATH_PERIOD_MS * (2f * Math.PI).toFloat()
        if (focusBreathPhase > (2f * Math.PI).toFloat()) {
            focusBreathPhase -= (2f * Math.PI).toFloat()
        }

        val targetL = if (vBatteryPct < 20) lidTiredL else 0.07f
        val targetR = if (vBatteryPct < 20) lidTiredR else 0.07f
        lidDroopL += (targetL - lidDroopL) * smoothAlpha(dtMs, lidTauL)
        lidDroopR += (targetR - lidDroopR) * smoothAlpha(dtMs, lidTauR)
        // Thinking lid: right-eye hint of concentration (7% — whisper, not focal point)
        val thinkLidTarget = if (vThinking) 0.07f else 0f
        thinkLidSmooth += (thinkLidTarget - thinkLidSmooth) * smoothAlpha(dtMs, 350f)

        val smileLift = (mouthOpen * 14f).coerceIn(0f, 10f)
        val lowerLidTarget = when {
            vThinking  -> smileLift
            vListening -> maxOf(8f, smileLift)
            else       -> smileLift
        }
        lowerLidSmooth += (lowerLidTarget - lowerLidSmooth) * smoothAlpha(dtMs, 200f)

        val vergenceTarget = if (vThinking) maxOf(vVergence, 0.3f) else vVergence
        vergenceSmooth += (vergenceTarget - vergenceSmooth) * smoothAlpha(dtMs, 280f)

        if (vThinking) {
            thinkEndedAt = 0L
            if (nextThinkGlanceAt == 0L) {
                thinkGlanceActive = true
                // One side chosen per glance episode, not continuously varied within
                // it -- previously hardcoded to always the same side (left), with no
                // documented reason found in history. Magnitude range unchanged.
                val thinkGlanceSide = if (Random.nextBoolean()) 1f else -1f
                thinkGlanceSideX  = thinkGlanceSide * (35f + Random.nextFloat() * 15f)
                nextThinkGlanceAt = 1L
            }
        } else {
            if (thinkGlanceActive) thinkEndedAt = now  // record moment thinking stopped
            thinkGlanceActive = false; nextThinkGlanceAt = 0L; thinkGlanceSideX = 0f
        }
        // Micro-drift: slow organic wandering around the upper-left-or-right anchor while thinking
        val thinkMicroX = if (thinkGlanceActive) sin(now / 1400.0).toFloat() * 6f else 0f
        val thinkMicroY = if (thinkGlanceActive) cos(now / 1100.0).toFloat() * 4f else 0f
        val thinkGazeTargetY = if (thinkGlanceActive) -32f + thinkMicroY else 0f
        val thinkGazeTargetX = if (thinkGlanceActive) thinkGlanceSideX + thinkMicroX else 0f
        // Reconnect snap: fast tau for ~400ms after thinking ends so eyes return to user visibly
        val reconnecting = !vThinking && thinkEndedAt > 0L && (now - thinkEndedAt) < 400L
        val thinkGazeTau = if (reconnecting) 80f else 350f
        thinkGazeY += (thinkGazeTargetY - thinkGazeY) * smoothAlpha(dtMs, thinkGazeTau)
        thinkGazeX += (thinkGazeTargetX - thinkGazeX) * smoothAlpha(dtMs, thinkGazeTau)

        if (!vListening && !vThinking) {
            if (now >= nextBrowMicroAt) {
                browMicroTarget = (Random.nextFloat() * 2f - 1f) * 4f
                nextBrowMicroAt = now + Random.nextLong(3000, 8000)
            }
            browMicroY += (browMicroTarget - browMicroY) * smoothAlpha(dtMs, 1200f)
        } else {
            browMicroY += (0f - browMicroY) * smoothAlpha(dtMs, 300f)
        }

        // Silent Arrival Acknowledgment v1. Rise/hold/decay: target holds at
        // the full lift until noticePulseUntilMs, then drops to 0 -- rising
        // faster (220ms tau) than it decays (480ms tau) so it reads as a
        // deliberate, considered raise-and-settle rather than a startled
        // snap or a slow ambient drift. noticePulseUntilMs == 0L (no pulse
        // ever requested, or fully finished) behaves identically to "already
        // past the hold window" -- target is 0f either way.
        val noticePulseTarget = if (now < noticePulseUntilMs) NOTICE_PULSE_LIFT_PX else 0f
        val noticePulseTau = if (noticePulseTarget > noticePulse) NOTICE_PULSE_RISE_TAU_MS else NOTICE_PULSE_DECAY_TAU_MS
        noticePulse += (noticePulseTarget - noticePulse) * smoothAlpha(dtMs, noticePulseTau)

        // Emotional Face v1 -- PLEASED/UNCERTAIN pulses. Same rise/hold/decay
        // shape as noticePulse above, each at its own magnitude/timing (see
        // the constants' own doc comments) so the three read as distinct
        // events rather than variations on one animation.
        val pleasedPulseTarget = if (now < pleasedPulseUntilMs) PLEASED_BROW_LIFT_PX else 0f
        val pleasedPulseTau = if (pleasedPulseTarget > pleasedPulse) PLEASED_RISE_TAU_MS else PLEASED_DECAY_TAU_MS
        pleasedPulse += (pleasedPulseTarget - pleasedPulse) * smoothAlpha(dtMs, pleasedPulseTau)

        val uncertainPulseTarget = if (now < uncertainPulseUntilMs) UNCERTAIN_BROW_PRIMARY_PX else 0f
        val uncertainPulseTau = if (uncertainPulseTarget > uncertainPulse) UNCERTAIN_RISE_TAU_MS else UNCERTAIN_DECAY_TAU_MS
        uncertainPulse += (uncertainPulseTarget - uncertainPulse) * smoothAlpha(dtMs, uncertainPulseTau)

        // ATTENTIVE is sustained, not a pulse -- a single tau smooths both
        // the rise (when the caller reports genuine sustained direct
        // address) and the fall (when it stops), same idiom as
        // listeningBiasSmooth above.
        val attentiveTarget = if (vAttentive) 1f else 0f
        attentiveSmooth += (attentiveTarget - attentiveSmooth) * smoothAlpha(dtMs, ATTENTIVE_TAU_MS)

        // Round 2 fix: PLEASED/UNCERTAIN's mouth release, deferred until
        // speaking has genuinely finished (not merely "isn't true right
        // now," which is equally true during MainActivity's own pre-
        // dispatch delay before speaking has even started) -- see
        // ScoutExpressionPriority.shouldReleaseDeferredMouthExpression()'s
        // doc comment. The brow pulses above are completely unaffected --
        // pleasedPulse/uncertainPulse keep aging on their original,
        // immediate clock regardless of any of this.
        if (pleasedMouthArmed && vSpeaking) pleasedMouthSawSpeaking = true
        if (ScoutExpressionPriority.shouldReleaseDeferredMouthExpression(
                armed = pleasedMouthArmed,
                isSpeaking = vSpeaking,
                sawSpeakingWhileArmed = pleasedMouthSawSpeaking,
                armedForMs = now - pleasedMouthArmedAtMs,
                armTimeoutMs = MOUTH_EXPRESSION_ARM_TIMEOUT_MS
            )) {
            pleasedMouthUntilMs = now + PLEASED_HOLD_MS
            pleasedMouthArmed = false
            pleasedMouthSawSpeaking = false
        }
        val pleasedMouthTarget = if (now < pleasedMouthUntilMs) 1f else 0f
        val pleasedMouthTau = if (pleasedMouthTarget > pleasedMouthIntensity) PLEASED_RISE_TAU_MS else PLEASED_DECAY_TAU_MS
        pleasedMouthIntensity += (pleasedMouthTarget - pleasedMouthIntensity) * smoothAlpha(dtMs, pleasedMouthTau)

        // Expression System v3 -- dispatch-safe SPEAKING-mouth intensity.
        // Deliberately reads pleasedMouthArmed (unaffected by the release
        // block above, which only ever clears it while !vSpeaking -- so
        // this stays true for the entire speaking window) and the current,
        // real vSpeaking -- never browExpressionOwner or any brow-pulse
        // magnitude. See ScoutExpressionPose.speakingMouthIntensityTarget().
        val pleasedSpeakingTarget = ScoutExpressionPose.speakingMouthIntensityTarget(
            armed = pleasedMouthArmed, isSpeaking = vSpeaking
        )
        val pleasedSpeakingTau = if (pleasedSpeakingTarget > pleasedSpeakingMouthIntensity) PLEASED_RISE_TAU_MS else PLEASED_DECAY_TAU_MS
        pleasedSpeakingMouthIntensity += (pleasedSpeakingTarget - pleasedSpeakingMouthIntensity) * smoothAlpha(dtMs, pleasedSpeakingTau)

        if (uncertainMouthArmed && vSpeaking) uncertainMouthSawSpeaking = true
        if (ScoutExpressionPriority.shouldReleaseDeferredMouthExpression(
                armed = uncertainMouthArmed,
                isSpeaking = vSpeaking,
                sawSpeakingWhileArmed = uncertainMouthSawSpeaking,
                armedForMs = now - uncertainMouthArmedAtMs,
                armTimeoutMs = MOUTH_EXPRESSION_ARM_TIMEOUT_MS
            )) {
            uncertainMouthUntilMs = now + UNCERTAIN_HOLD_MS
            uncertainMouthArmed = false
            uncertainMouthSawSpeaking = false
        }
        val uncertainMouthTarget = if (now < uncertainMouthUntilMs) 1f else 0f
        val uncertainMouthTau = if (uncertainMouthTarget > uncertainMouthIntensity) UNCERTAIN_RISE_TAU_MS else UNCERTAIN_DECAY_TAU_MS
        uncertainMouthIntensity += (uncertainMouthTarget - uncertainMouthIntensity) * smoothAlpha(dtMs, uncertainMouthTau)

        // Expression System v3 -- same dispatch-safe treatment as PLEASED above.
        val uncertainSpeakingTarget = ScoutExpressionPose.speakingMouthIntensityTarget(
            armed = uncertainMouthArmed, isSpeaking = vSpeaking
        )
        val uncertainSpeakingTau = if (uncertainSpeakingTarget > uncertainSpeakingMouthIntensity) UNCERTAIN_RISE_TAU_MS else UNCERTAIN_DECAY_TAU_MS
        uncertainSpeakingMouthIntensity += (uncertainSpeakingTarget - uncertainSpeakingMouthIntensity) * smoothAlpha(dtMs, uncertainSpeakingTau)

        // Expression ownership: resolved once per frame, read by
        // drawBrow()/drawMouth() below. "Active" for each pulse-based
        // candidate is its own current magnitude clearing a small epsilon --
        // once a pulse decays past that point, ownership falls through to
        // the next candidate in priority order on its own, with no separate
        // expiry bookkeeping needed here. Note the brow and mouth resolvers
        // deliberately read different magnitudes for the same expression --
        // the brow pulse (immediate) for resolveBrowOwner(), the mouth's own
        // independently-released intensity for resolveMouthOwner() -- see
        // the round 2 fix above.
        browExpressionOwner = ScoutExpressionPriority.resolveBrowOwner(
            isThinking = vThinking,
            isListening = vListening,
            uncertainActive = uncertainPulse > 0.5f,
            pleasedActive = pleasedPulse > 0.5f,
            noticeActive = noticePulse > 0.5f,
            attentiveActive = vAttentive
        )
        mouthExpressionOwner = ScoutExpressionPriority.resolveMouthOwner(
            isSpeaking = vSpeaking,
            isThinking = vThinking,
            isListening = vListening,
            uncertainActive = uncertainMouthIntensity > 0.02f,
            pleasedActive = pleasedMouthIntensity > 0.02f
        )

        // Expression System v3 -- the single coordinated pose for this
        // frame, replacing the scattered per-function owner-switches v1/v2
        // left in drawBrow()/drawEye()/drawMouth(). browProgress is the
        // same 0..1 normalization each of those already used independently
        // (attentiveSmooth for ATTENTIVE; pulse/its own full-amplitude
        // constant for PLEASED/UNCERTAIN); closedMouthIntensity is whichever
        // of pleasedMouthIntensity/uncertainMouthIntensity applies to
        // mouthExpressionOwner, unchanged from how drawMouth() already read
        // them. browOwner and mouthOwner are deliberately independent
        // inputs -- see ExpressionPose's own doc comment for why they may
        // legitimately disagree (e.g. mid-speech).
        val browProgress = when (browExpressionOwner) {
            ScoutExpressionLayer.ATTENTIVE -> attentiveSmooth
            ScoutExpressionLayer.PLEASED   -> pleasedPulse / PLEASED_BROW_LIFT_PX
            ScoutExpressionLayer.UNCERTAIN -> uncertainPulse / UNCERTAIN_BROW_PRIMARY_PX
            else -> 0f
        }
        val closedMouthIntensity = when (mouthExpressionOwner) {
            ScoutExpressionLayer.PLEASED   -> pleasedMouthIntensity
            ScoutExpressionLayer.UNCERTAIN -> uncertainMouthIntensity
            else -> 0f
        }
        currentPose = ScoutExpressionPose.forOwner(
            browOwner = browExpressionOwner,
            browProgress = browProgress,
            mouthOwner = mouthExpressionOwner,
            closedMouthIntensity = closedMouthIntensity,
            pleasedSpeakingIntensity = pleasedSpeakingMouthIntensity,
            uncertainSpeakingIntensity = uncertainSpeakingMouthIntensity
        )

        // Per-eye expression lower lids: emotions tighten/relax each cheek
        // independently. currentPose.lowerLidL/R already carry PLEASED's
        // symmetric "eyes crinkle warmly" cue and UNCERTAIN's one-sided
        // (right eye only) narrowing -- computed once, above, instead of
        // re-derived here.
        val exprTargetL = when {
            vThinking  -> 1f   // barely perceptible sympathetic tighten
            vListening -> 1f
            else       -> 0f
        } + currentPose.lowerLidL
        val exprTargetR = when {
            vThinking  -> 2f   // subtle tighten — brow is the hero, this is support
            vListening -> 1f
            else       -> 0f
        } + currentPose.lowerLidR
        lowerLidExprL += (exprTargetL - lowerLidExprL) * smoothAlpha(dtMs, 250f)
        lowerLidExprR += (exprTargetR - lowerLidExprR) * smoothAlpha(dtMs, 250f)

        val hasExternalGaze = abs(vLookTargetX) > 1f || abs(vLookTargetY) > 1f
        if (!hasExternalGaze) {
            if (now >= nextDriftChangeAt) {
                idleDriftTargetX  = (Random.nextFloat() * 2f - 1f) * 5f
                idleDriftTargetY  = (Random.nextFloat() * 2f - 1f) * 3f
                nextDriftChangeAt = now + Random.nextLong(2500, 5500)
            }
            idleDriftX += (idleDriftTargetX - idleDriftX) * smoothAlpha(dtMs, 2200f)
            idleDriftY += (idleDriftTargetY - idleDriftY) * smoothAlpha(dtMs, 2200f)
        } else {
            idleDriftX += (0f - idleDriftX) * smoothAlpha(dtMs, 500f)
            idleDriftY += (0f - idleDriftY) * smoothAlpha(dtMs, 500f)
        }

        if (now >= nextSaccadeAt) {
            // Saccade X range reduced 1.5f → 1.0f — combined with inward bias,
            // ±1.5 was enough to push the far eye noticeably nose-ward.
            saccadeTargetX = (Random.nextFloat() * 2f - 1f) * 1.0f
            saccadeTargetY = (Random.nextFloat() * 2f - 1f) * 1.0f
            saccadeDecayMs = Random.nextFloat() * 800f + 600f
            nextSaccadeAt  = now + Random.nextLong(4000, 9000)
        }
        val saccadeTau = if (vThinking) 600f else 80f
        saccadeX       += (saccadeTargetX - saccadeX) * smoothAlpha(dtMs, saccadeTau)
        saccadeY       += (saccadeTargetY - saccadeY) * smoothAlpha(dtMs, saccadeTau)
        saccadeTargetX += (0f - saccadeTargetX) * smoothAlpha(dtMs, saccadeDecayMs)
        saccadeTargetY += (0f - saccadeTargetY) * smoothAlpha(dtMs, saccadeDecayMs)

        // Micro-tremor: tiny constant random iris drift — active when Scout is engaged
        val isEngaged = vListening || vSpeaking || vThinking || hasExternalGaze
        if (isEngaged) {
            if (now >= nextMicroTremorAt) {
                microTremorTargetX = (Random.nextFloat() * 2f - 1f) * 0.9f
                microTremorTargetY = (Random.nextFloat() * 2f - 1f) * 0.55f
                nextMicroTremorAt  = now + Random.nextLong(500, 1600)
            }
        } else {
            microTremorTargetX = 0f
            microTremorTargetY = 0f
        }
        microTremorX += (microTremorTargetX - microTremorX) * smoothAlpha(dtMs, 380f)
        microTremorY += (microTremorTargetY - microTremorY) * smoothAlpha(dtMs, 380f)

        // Whole-face idle drift: slow wandering of the entire face position as one unit
        if (now >= nextFaceDriftAt) {
            faceIdleDriftTargetX = (Random.nextFloat() * 2f - 1f) * 3f
            faceIdleDriftTargetY = (Random.nextFloat() * 2f - 1f) * 2f
            nextFaceDriftAt      = now + Random.nextLong(3500, 7000)
        }
        faceIdleDriftX += (faceIdleDriftTargetX - faceIdleDriftX) * smoothAlpha(dtMs, 2800f)
        faceIdleDriftY += (faceIdleDriftTargetY - faceIdleDriftY) * smoothAlpha(dtMs, 2800f)

        // The head follows the eyes: quick enough to read as one look, late enough
        // that the eyes clearly lead. Thinking glances are short, so it is faster there.
        // Two steps each, so the head eases into a turn instead of starting at full speed.
        val headTau = if (vThinking) 130f else 230f
        headTurnStep += (ScoutHeadTurn.amount(lookX, 80f) - headTurnStep) * smoothAlpha(dtMs, headTau)
        headTurn += (headTurnStep - headTurn) * smoothAlpha(dtMs, headTau)
        // Talking while looking down: the head dips less, so a wide-open mouth stays on screen.
        val tiltWanted = ScoutHeadTurn.amount(lookY, 54f)
        val tiltTarget = if (vSpeaking && tiltWanted > 0f) tiltWanted * 0.35f else tiltWanted
        headTiltStep += (tiltTarget - headTiltStep) * smoothAlpha(dtMs, headTau)
        headTilt += (headTiltStep - headTilt) * smoothAlpha(dtMs, headTau)

        // FIX 2: spring tuned for snappier iris motion.
        // springK 0.24 → 0.28 — faster acceleration toward gaze target.
        // dampK   0.83 → 0.80 — slightly less resistance, livelier feel.
        // Travel multiplier in drawEye() is 0.55 → 0.68 for wider left/right range.
        // Slightly calmer to reduce tiny twitching while keeping visible motion.
        val springK  = 0.34f
        val dampK    = 0.78f
        val dtScale  = dtMs / 16f

        val thinkingScanX = if (vThinking) {

            0f

        } else {

            0f

        }

        // Speaking keeps eye contact: MainActivity keeps reporting where the
        // listener is during a reply, so the eyes follow instead of re-centring.
        body.update(
            now, dtMs, hearing = vHearing, speaking = vSpeaking, thinking = vThinking || vDownloading,
            personPresent = vPersonPresent, attentive = vAttentive,
            pleased = now < pleasedPulseUntilMs, uncertain = now < uncertainPulseUntilMs,
            tired = vBatteryPct < 20
        )
        // An open microphone is a quiet readiness; a voice brings his full attention.
        val listenTarget = if (vHearing) 1f else if (vListening) 0.35f else 0f
        listenAmount += (listenTarget - listenAmount) * smoothAlpha(dtMs, if (listenTarget > listenAmount) 260f else 700f)
        thinkAmount += ((if (vThinking) 1f else 0f) - thinkAmount) * smoothAlpha(dtMs, 240f)
        thinkingHand.update(dtMs, vThinking, vSpeaking, lookingLeft = thinkGlanceSideX < 0f)

        val targetX = if (vDownloading) {
            0f
        } else {
            if (vThinking) thinkGazeX + idleDriftX * 0.3f else vLookTargetX + idleDriftX + thinkingScanX + body.lookX
        }

        val targetY = if (vDownloading) {
            0f
        } else {
            if (vThinking) thinkGazeY + idleDriftY * 0.5f else vLookTargetY + idleDriftY + body.lookY
        }

        if (vThinking || vDownloading || vSpeaking) {
            lookVX = 0f
            lookVY = 0f
            lookX += (targetX - lookX) * smoothAlpha(dtMs, 190f)
            lookY += (targetY - lookY) * smoothAlpha(dtMs, 190f)
        } else {
            // Semi-implicit Euler: damping divided out rather than subtracted — stable at any
            // frame time. Explicit Euler oscillates (velocity sign-flips) when dampK*dtScale > 1,
            // which happens on any frame slower than ~20ms. A32 routinely exceeds that.
            val ax  = (targetX - lookX) * springK * dtScale
            val ay  = (targetY - lookY) * springK * dtScale
            val div = 1f + dampK * dtScale
            lookVX  = (lookVX + ax) / div
            lookVY  = (lookVY + ay) / div
            lookX  += lookVX * dtScale
            lookY  += lookVY * dtScale
        }

        lookX = lookX.coerceIn(-80f, 80f)
        lookY = lookY.coerceIn(-55f, 55f)

        val shift = abs(targetX - lookX) + abs(targetY - lookY)
        if (shift < 8f) gazeShiftSeen = false
        else if (shift > 26f && !gazeShiftSeen) {
            gazeShiftSeen = true
            if (!blinking && nextBlinkAt != 0L && body.blinkOnGazeShift(now, shift)) nextBlinkAt = now
        }

        if (nextBlinkAt == 0L) nextBlinkAt = now + Random.nextLong(2800, 6500)
        if (now >= nextBlinkAt && !blinking) {
            val isFollowUp = pendingDoubleBlink
            pendingDoubleBlink = false

            blinking      = true
            body.onBlink(now)
            blinkPhaseL   = 0f
            blinkPhaseR   = 0f
            blinkLead     = if (Random.nextBoolean()) -1 else 1
            blinkLagPhase = 0.12f + Random.nextFloat() * 0.16f
            blinkSpeed    = when {
                isFollowUp       -> 1.25f + Random.nextFloat() * 0.30f  // follow-up blinks are snappier
                vBatteryPct < 20 -> 0.55f + Random.nextFloat() * 0.20f
                else             -> 0.85f + Random.nextFloat() * 0.40f
            }
            blinkMaxPhase  = if (!isFollowUp && Random.nextFloat() < 0.18f) 1.35f else 2.0f
            blinkDipY      = if (isFollowUp) 3f else 6f   // follow-up blinks have a shallower dip
            blinkBrowRelax = 5f

            if (isFollowUp) {
                // Resume normal interval after the second blink of a double
                nextBlinkAt = now + if (vBatteryPct < 20) {
                    Random.nextLong(8000, 15000)
                } else {
                    Random.nextLong(3200, 7800)
                }
            } else {
                // 21% chance to schedule a quick follow-up double blink
                if (Random.nextFloat() < 0.21f && vBatteryPct >= 20) {
                    pendingDoubleBlink = true
                    nextBlinkAt = now + Random.nextLong(130, 270)
                } else {
                    nextBlinkAt = now + if (vBatteryPct < 20) {
                        Random.nextLong(8000, 15000)
                    } else {
                        Random.nextLong(3200, 7800)
                    }
                }
            }
        }

        if (blinking) {
            val step = (dtMs / 160f) * blinkSpeed
            if (blinkLead < 0) {
                blinkPhaseL += step
                if (blinkPhaseL >= blinkLagPhase) blinkPhaseR += step
            } else {
                blinkPhaseR += step
                if (blinkPhaseR >= blinkLagPhase) blinkPhaseL += step
            }

            fun blinkCurve(phase: Float): Float {
                val t = phase.coerceIn(0f, blinkMaxPhase)
                val n = t / blinkMaxPhase
                return if (n <= 0.5f) easeInOut(n * 2f)
                else 1f - easeInOut((n - 0.5f) * 2f)
            }

            blinkL = blinkCurve(blinkPhaseL).coerceIn(0f, 1f)
            blinkR = blinkCurve(blinkPhaseR).coerceIn(0f, 1f)

            if (blinkPhaseL >= blinkMaxPhase && blinkPhaseR >= blinkMaxPhase) {
                blinking = false
                blinkL *= 0.18f
                blinkR *= 0.18f
            }
        } else {
            blinkL -= blinkL * smoothAlpha(dtMs, 58f)
            blinkR -= blinkR * smoothAlpha(dtMs, 58f)
        }

        // Secondary blink motion decays back to rest after each blink
        blinkDipY      += (0f - blinkDipY)      * smoothAlpha(dtMs, 160f)
        blinkBrowRelax += (0f - blinkBrowRelax) * smoothAlpha(dtMs, 200f)

        if (vSpeaking) {
            speechPhase += dtMs / 85f

            // Speaking Mouth v1: decay the range-timed impulse every frame,
            // unconditionally, regardless of whether a new onRangeStart()
            // event arrived this frame -- this is what produces a smooth
            // fade between events instead of the old fixed-period cycling.
            // Never touches speechPhase/speechSmooth/mouthOpen directly;
            // only feeds the branch selection and target below.
            speechRangeImpulse += (0f - speechRangeImpulse) *
                    smoothAlpha(dtMs, SPEECH_RANGE_DECAY_TAU_MS)

            if (wordBeats.update(dtMs)) speechRangeImpulse = max(speechRangeImpulse, SPEECH_RANGE_BEAT)

            // An ordinary pause closes the mouth. Only a silence longer than that, while he is
            // still talking, hands over to the synthetic movement until the next word arrives.
            if (ScoutSpeechRangeMouth.isRangeDriven(speechRangeEstablished) && !wordBeats.engineWentQuiet) {
                // Real speech-timed path: at least one onRangeStart() event
                // has been seen for the current dispatch -- this path now
                // owns the mouth exclusively for the REST of that dispatch
                // (see the else-if/else below, both permanently skipped once
                // this is true), matching "once usable range callbacks are
                // established for a dispatch, the speech-timed path should
                // own the mouth for the remainder of that dispatch." A
                // pause between callbacks is handled entirely by
                // speechRangeImpulse's own continuous decay above -- never
                // by falling out of this branch.
                val target = speechRangeImpulse.coerceIn(0f, 1f)
                mouthOpen += (target - mouthOpen) * smoothAlpha(dtMs, SPEECH_RANGE_MOUTH_TAU_MS)
            } else if (speechSmooth > 0.05f) {
                // Unchanged, pre-existing branch -- dead in production today
                // since nothing calls setSpeechLevel() (see that method's own
                // doc comment for why this feature deliberately does not
                // reuse it), left exactly as it was.
                val jitter = Random.nextFloat() * 0.14f - 0.07f
                val target = (speechSmooth * 0.85f + jitter + 0.10f).coerceIn(0f, 1f)
                mouthOpen += (target - mouthOpen) * smoothAlpha(dtMs, 38f)
            } else {
                // Unchanged, pre-existing synthetic fallback -- still exactly
                // what runs whenever the current dispatch has not (yet, or
                // ever) produced a usable onRangeStart() event. Required
                // fail-safe: real-device onRangeStart() reliability on
                // Samsung TTS is unproven, so Scout must never go motionless
                // if no events arrive.
                val wave   = (sin(speechPhase.toDouble()) * 0.5 + 0.5).toFloat()
                val burst  = (sin(speechPhase.toDouble() * 2.618) * 0.5 + 0.5).toFloat()
                val jitter = Random.nextFloat() * 0.08f
                // Taking over partway through: match how wide the reported words were opening it.
                val size = if (speechRangeEstablished) 0.55f else 1f
                val target = (wave * 0.20f + burst * 0.11f + jitter + 0.05f).coerceIn(0f, 0.42f) * size
                mouthOpen += (target - mouthOpen) * smoothAlpha(dtMs, 42f)
            }
        } else {
            speechPhase  = 0f
            speechSmooth = 0f
            // Speaking Mouth v1: unified with every other kind of speech
            // completion via ScoutFaceView.setSpeaking(false), which
            // MainActivity's finishSpeechDispatch() already calls for
            // NATURAL/ENGINE_ERROR/USER_INTERRUPTED alike -- so tap-to-
            // interrupt, a natural finish, and an engine error all return
            // this state to rest through this exact same line, with no
            // special-casing needed here.
            speechRangeImpulse     = 0f
            speechRangeEstablished = false
            mouthOpen   += (0f - mouthOpen) * smoothAlpha(dtMs, 120f)
        }

        mouthOpen = mouthOpen.coerceIn(0f, 1f)
        blinkL    = blinkL.coerceIn(0f, 1f)
        blinkR    = blinkR.coerceIn(0f, 1f)
    }

    private fun smoothAlpha(dtMs: Float, tauMs: Float): Float =
        (1f - exp(-dtMs / tauMs)).coerceIn(0f, 1f)

    private fun easeInOut(t: Float): Float {
        val x = t.coerceIn(0f, 1f)
        return x * x * (3f - 2f * x)
    }

    // ======================================================
    //  SCHEDULING
    // ======================================================
    private val tickRunnable = Runnable { postInvalidateOnAnimation() }

    private fun requestActiveFrame() {
        idleMode = false
        removeCallbacks(tickRunnable)
        postInvalidateOnAnimation()
    }

    private fun scheduleNextFrame(now: Long) {
        val movingBody     = body.isMoving || vHearing || thinkAmount > 0.01f || thinkingHand.isVisible ||
                abs(listenAmount - (if (vHearing) 1f else if (vListening) 0.35f else 0f)) > 0.01f
        val movingGaze     = movingBody || abs(vLookTargetX - lookX) > 0.6f || abs(vLookTargetY - lookY) > 0.6f
        val movingSpring   = abs(lookVX) > 0.1f || abs(lookVY) > 0.1f
        val movingSaccade  = abs(saccadeX) > 0.3f || abs(saccadeY) > 0.3f
        val movingBrow     = abs(browMicroY - browMicroTarget) > 0.3f
        val movingVergence = abs(
            vergenceSmooth - (if (vThinking) maxOf(vVergence, 0.3f) else vVergence)
        ) > 0.01f
        val movingMouth    = abs(mouthOpen) > 0.01f

        val smileLift = (mouthOpen * 14f).coerceIn(0f, 10f)
        val lowerLidTarget = when {
            vThinking  -> smileLift
            vListening -> maxOf(8f, smileLift)
            else       -> smileLift
        }
        val movingLowerLid   = abs(lowerLidSmooth - lowerLidTarget) > 0.3f ||
                               lowerLidExprL > 0.1f || lowerLidExprR > 0.1f
        // Keep ticking while listening bias is transitioning
        val movingListenBias = abs(listeningBiasSmooth - (if (vListening) 10f else 0f)) > 0.1f
        // Keep ticking while locked on so focus breathing renders each frame
        val isLockedOn       = abs(vLookTargetX) > 1f || abs(vLookTargetY) > 1f

        val movingTremor    = (abs(microTremorX) + abs(microTremorY)) > 0.05f
        val movingGazeDrift = abs(headTurn) > 0.001f || abs(headTilt) > 0.001f
        val movingThinkLid  = thinkLidSmooth > 0.004f
        // Silent Arrival Acknowledgment v1: keep ticking through the whole
        // rise/hold/decay, not just while noticePulse itself is above the
        // epsilon -- otherwise the hold phase (noticePulse already at its
        // flat peak, nothing "moving") could let idle mode kick in and delay
        // the eventual decay tick.
        val movingNotice = noticePulse > 0.05f || now < noticePulseUntilMs

        // Emotional Face v1: same "keep ticking through the whole rise/hold/
        // decay" reasoning as movingNotice above, for the two new pulses;
        // ATTENTIVE keeps ticking while its smoothed value hasn't yet
        // settled at its current target (mirrors movingListenBias's shape).
        val movingPleased   = pleasedPulse > 0.05f || now < pleasedPulseUntilMs
        val movingUncertain = uncertainPulse > 0.05f || now < uncertainPulseUntilMs
        val movingAttentive = abs(attentiveSmooth - (if (vAttentive) 1f else 0f)) > 0.01f
        // Round 2 fix: keep ticking through the whole armed-and-waiting
        // window too (not just once the mouth's own curve is actually
        // moving) -- otherwise idle mode could in principle delay noticing
        // the exact frame speaking ends and the mouth should release.
        val movingPleasedMouth = pleasedMouthArmed || pleasedMouthIntensity > 0.05f || now < pleasedMouthUntilMs
        val movingUncertainMouth = uncertainMouthArmed || uncertainMouthIntensity > 0.05f || now < uncertainMouthUntilMs

        val active = vSpeaking || vListening || vThinking || vDownloading ||
                blinking || movingGaze || movingSpring || movingSaccade ||
                movingBrow || movingVergence || movingMouth ||
                movingLowerLid || movingListenBias || isLockedOn ||
                micSmooth > 0.04f || movingTremor || movingGazeDrift || movingThinkLid ||
                movingNotice || movingPleased || movingUncertain || movingAttentive ||
                movingPleasedMouth || movingUncertainMouth

        // Nearly still: only breathing, drift and other slow motion. He spends most of his day
        // like this with the microphone open, and drawing it at the screen's full rate (120 Hz
        // on a Fold) costs heat and battery for no visible gain. Anything the eye can follow
        // still gets every frame.
        // The same goes for a long think: once his pose has settled, only his slow wandering
        // gaze is left, and the phone needs its strength for the answer.
        val settlingThought = abs(thinkAmount - (if (vThinking) 1f else 0f)) > 0.02f
        val quick = vSpeaking || vDownloading || settlingThought || thinkingHand.isMoving || blinking || waveActive ||
                body.isMoving || movingMouth || movingNotice || movingPleased ||
                movingUncertain || movingAttentive || movingPleasedMouth || movingUncertainMouth ||
                movingListenBias ||
                abs(listenAmount - (if (vHearing) 1f else if (vListening) 0.35f else 0f)) > 0.02f ||
                abs((if (vThinking) thinkGazeX else vLookTargetX) - lookX) > 7f ||
                abs((if (vThinking) thinkGazeY else vLookTargetY) - lookY) > 7f ||
                abs(lookVX) > 0.5f || abs(lookVY) > 0.5f ||
                abs(headTurnStep - headTurn) > 0.02f || abs(headTiltStep - headTilt) > 0.02f

        if (quick) {
            idleMode = false
            removeCallbacks(tickRunnable)
            postInvalidateOnAnimation()
        } else if (active) {
            idleMode = false
            removeCallbacks(tickRunnable)
            postDelayed(tickRunnable, CALM_TICK_MS)
        } else {
            if (!idleMode) {
                idleMode = true
                removeCallbacks(tickRunnable)
            }
            val untilBlink = (nextBlinkAt - now).coerceAtLeast(0L)
            val delay = if (untilBlink in 1..15000) max(16L, untilBlink) else idleTickMs
            postDelayed(tickRunnable, delay)
        }
    }
}