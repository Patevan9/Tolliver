Last updated: December 27, 2026
Based on branch: `claude/youthful-ride-y8pb92` (Finish Mode, not merged to `main`)
Status: Current Priorities, In Progress and Next Recommended Tasks updated December 27,
2026. Current Blockers and the rest of Parked Ideas were not re-checked in this pass.
Resume point: `HANDOFF.md`.

# Scout — Main Build Path (Active)

What's actually being worked on right now. Completed work is removed from this document, not marked done — see `Scout_Master_Summary.md` for history. See `Architecture.md` for how the system fits together and `MainActivity Cleanup.md` for technical-debt detail behind any item referenced here.

---

## Current Priorities

1. **First real use on the Galaxy Fold 7.** The Finish Mode branch needs a hands-on session: eye contact, who-is-talking, voice, face recognition, folding, speed and battery. None of that can be proven on an emulator.
2. **Settle signing before installing.** An update keeps memories only if it is signed with the same key as the app already on the phone. See `HANDOFF.md`.

---

## Current Blockers

- **Play Asset Delivery (PAD) wiring** — `ModelDownloadActivity` currently delivers the ~669MB TinyLlama model via Android's `DownloadManager` from a GitHub Release asset URL, which works end-to-end (this replaced an earlier unfilled-placeholder state). Wiring Play Asset Delivery as an alternative/replacement delivery mechanism for a real Play Store release is still unstarted — not urgent since the current mechanism is functional, but worth deciding on before a real store submission.
- **Play Store listing** — description, screenshots, content rating, and the privacy-policy link for the store listing itself are not yet prepared (separate from the in-app privacy policy dialog, which is done).
- **Open Source Credits screen** — `THIRD_PARTY_NOTICES.md` exists in the repo (MobileFaceNet's MIT license documented) but there's no in-app screen surfacing it yet; needed before a store launch.

---

## In Progress

- **Presence Layer**: production values restored on the Finish Mode branch (75 minutes and 10 minutes). Diagnostic logging (tag `ScoutPresenceDebug`) is still there and should be removed or gated once behavior is confirmed on the phone.
- **Speaker focus** (`ScoutSpeakerFocus`): thresholds are reasoned, not tuned. They need real faces and voices.
- **Listening-reminder thresholds** (yaw tolerance, minimum face-height fraction, center-offset bound, sustain duration) are explicitly conservative test values, not final — tuning needs real-world evidence from an actual family conversation before they're considered settled.
- **`MainActivity.kt` decomposition** — the `brain` package split (intent routing, fact extraction, entity resolution, memory gating, prompt building already pulled out) is the intended direction; most of `MainActivity`'s remaining logic (camera, speech, presence orchestration) hasn't been extracted yet. `startCamera()` (~745 lines, six responsibilities in one function) is the single largest concrete target — see `MainActivity Cleanup.md` §1. Not started; recommended as its own dedicated session given the size and risk of behavioral regression.

---

## Parked Ideas

Deliberately not being worked on right now, either by explicit hold or because they depend on something else landing first:

- **Barge-in** (interrupting Scout mid-speech) — deliberately disabled. Caused a runaway interruption loop in earlier testing. Status: parked, not attempted again without a redesign.
- **Mike Forst (Amazon Astro) expert feedback** — contacted, responded positively, feedback still pending via email/call. When it arrives, it should inform `ScoutFaceView`'s animation timing, `ScoutPresenceDecider`'s social timing, and Scout's identity/response philosophy. Do not make changes in this area without his input in the meantime.
- **OpenAI/Claude client wiring** — keys can be saved via `ApiKeySetupActivity` (encrypted correctly) but no HTTP client exists for either provider; only Gemini is wired end-to-end. Hidden from the provider picker (`Provider.isAvailable = false`) until this is built.
- **Proposal Sandbox** — a "Want me to remember that?" confirmation step before Scout commits a taught fact. Not built.
- **Permanent vs. temporary memory sorting.** Not built.
- **Caring follow-up loop.** Not built.
- **Full mood system wiring** — `ScoutFaceView` has mood-adjacent animation states already; a complete mood system driven by presence/social-battery state is still conceptual.
- **Scout news feed** — future feature, not started; neither brain currently has any live-news awareness.
- **`VoiceBank`/`Phrases` consolidation** — two parallel phrase-pool mechanisms exist (see `MainActivity Cleanup.md` §2); no pressure to unify them right now, just a known inconsistency for whenever new phrase categories are added.
- **`HabitLayer`/`ScoutPresenceDecider` as process-wide singletons** — both currently reset their in-memory state on every Activity recreation (screen rotation), unlike `LlamaEngine`/`ScoutLlamaController`. Worth doing eventually using the same pattern, not urgent since the practical impact (a lost social-battery/habit-score reset on rotation) is minor.

---

## Next Recommended Tasks

In rough priority order:

1. Fold 7 hands-on session with the Finish Mode build, then fix what it shows.
2. Merge the Finish Mode branch once Patrick approves.
3. Low-risk, high-value cleanup pass: delete confirmed dead code (`ScoutDatabase.kt`, `PersonEntity.kt`, `VisionLabelFilter.kt`) and the now-unused Gradle dependencies (`androidx.room:*`, `com.squareup.okhttp3:okhttp`) — verified unused, no behavior risk. See `MainActivity Cleanup.md` §3.
4. Plan the `startCamera()` decomposition as its own dedicated session once the above is settled.
5. Prepare Play Store listing assets (description, screenshots, content rating) and the in-app Open Source Credits screen ahead of any real store submission.
