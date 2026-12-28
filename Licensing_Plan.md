# Tolliver Licensing Plan

Last updated: December 28, 2026
Status: **Plan only. Nothing here is built.** Patrick's direction: do not implement until he says so. Stability, facial expressions and real-device testing come first.

## The offer
- 7-day free trial with full access.
- $19.99 one-time purchase for lifetime access.
- No subscriptions. No advertisements.
- Free future updates to the companion app.
- Optional cloud AI through the user's own API key.
- The $19.99 includes Tolliver, his standard offline brain, and all regular companion app updates.

## Optional brain packs (Patrick, December 28, 2026)
- Larger, more capable local AI models may be offered as one-time purchases from $2.99 to $9.99.
- They are intelligence upgrades, **not different companions**. Tolliver's identity, memories, habits, personality and established architecture stay independent of the underlying AI model.
- Buying one is always optional. The standard Tolliver must remain a fully functional companion.

Suggested details (Claude's, not yet approved):
- Buying, switching or removing a pack never touches memories, face data, habits or settings. If a pack fails to download or load, he goes back to the standard brain and keeps working.
- Before purchase, say plainly how much storage and memory a pack needs, and do not offer one the phone cannot run.
- He never brings packs up himself in conversation. They live on a settings screen only.
- "Restore purchase" covers packs as well as lifetime access.
- Before selling any model, check that its license allows it and add the credits it requires.
- The candidate list and prices are in `Scout_Master_Summary.md` section 13. It predates the move to Qwen2.5 1.5B as the standard brain, so test every candidate against Qwen first: a pack must be clearly better to be worth paying for.

## What he says (Patrick's exact words)
**Day 5, spoken once:**
> "Just a friendly reminder — you have two days left in your free trial. I've enjoyed keeping you company, and I'd love to stick around."

**Day 7, when the trial ends:**
> "Your free trial has ended. If you'd like to keep me around, you can unlock lifetime access for $19.99. Everything I've learned about you will be here when you return."

Reminders are friendly, never repetitive and never emotionally pressuring.

## After the trial ends
- Pause normal companion functionality.
- Keep all memories, face recognition data, learned habits and settings.
- Keep purchase, privacy and data export options reachable.
- Restore everything immediately upon purchase.
- Support restoring a previous purchase.
- **Never delete user data because a trial expired.**

This replaces the earlier plan, where only advanced features locked and he kept greeting the family.

## Suggested details (Claude's, not yet approved)
- Day 5 means 5 full days used and 2 left. The trial ends after 7 full days.
- Speak a reminder only when someone is there and he is not in the middle of a conversation. Never cut off a reply or end the trial mid-sentence.
- Record that each message was spoken, so a restart or an update cannot repeat it. After the day 7 message, a quiet screen shows the choices.
- If Google Play cannot be reached, someone who has already bought stays unlocked. He works offline, so a missing connection must never lock out an owner.
- The price in the day 7 message should come from Google Play when it can, because it differs by country and may change.
- Purchase and restore use Google Play Billing with one permanent (non-consumable) product. Donations stay separate and never unlock anything.
- Existing testers must not find the app suddenly locked after an update.

## Facts in today's app that this must solve
- **Export is voice only** ("export brain"). It would be unreachable once he is paused, so it needs a button.
- **There is no import.** An exported file cannot be loaded back in yet.
- **Uninstalling erases his memories.** Memories are deliberately kept out of cloud backup, for privacy. "Everything I've learned about you will be here when you return" is true only while the app stays installed. The ended-trial screen should say so in plain words.
- Restoring a purchase brings back access, not memories, on a new or reset phone.
- Google Play refuses the current app ID (`com.example...`), so that comes before any purchase work.

## Questions for Patrick before building
1. When does the clock start? Suggested: when he is first ready to talk, so the large download does not use up trial time.
2. If nobody opens the app on day 5, "two days left" may be wrong later. Suggested: say nothing rather than something untrue, or approve a "one day left" version.
3. While paused, does his face still show, resting quietly? Suggested: yes, silent, with camera and microphone off.

## Tests it must pass
Full access through day 7. Each message once, across restarts and updates. Nothing deleted at expiry. Purchase unlocks at once. Restore works after a reinstall. An owner stays unlocked offline. Changing the phone's clock neither locks out an owner nor crashes the app. Export and privacy work while paused.
