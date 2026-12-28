# Tolliver Licensing Plan

Last updated: December 28, 2026
Status: **Approved plan, not built.** Patrick's direction: do not implement until told to. Stability, facial expressions and real-device testing come first. **Current testing versions must remain unrestricted: no trial clock, no reminders, no lock.**

> **Tolliver is the companion. The AI model is simply a replaceable component that assists him.**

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

Approved by Patrick:
- Users can freely switch between their purchased brains and the standard brain without losing memories. Buying, switching or removing a pack never touches memories, face data, habits or settings.
- If a larger brain fails to download, load or run, Tolliver safely returns to his standard brain and keeps working.
- A larger model must show a meaningful improvement in intelligence over the standard brain before it is offered for sale.
- Hardware compatibility considers RAM, storage, processing speed, heat and battery use. People see what a pack needs before buying, and a phone that cannot run it is not offered it.
- He never brings packs up himself in conversation. They live on a settings screen only.
- Restoring a purchase covers packs as well as lifetime access.
- Before selling any model, check that its license allows it and add the credits it requires.

Note:
- The candidate list and prices are in `Scout_Master_Summary.md` section 13. It predates the move to Qwen2.5 1.5B as the standard brain, so test every candidate against Qwen first: a pack must be clearly better to be worth paying for.

## What he says (Patrick's exact words)
**Day 5, spoken once:**
> "Just a friendly reminder — you have two days left in your free trial. I've enjoyed keeping you company, and I'd love to stick around."

**Day 6, only if the day 5 reminder was missed.** Same friendly message with the correct time left. Wording adapted from Patrick's by Claude:
> "Just a friendly reminder — you have one day left in your free trial. I've enjoyed keeping you company, and I'd love to stick around."

**Day 7, when the trial ends:**
> "Your free trial has ended. If you'd like to keep me around, you can unlock lifetime access for $19.99. Everything I've learned about you will be here when you return."

One reminder in total: day 5 or day 6, never both, never repeated. Reminders are friendly, never repetitive and never emotionally pressuring.

## After the trial ends
- Pause normal companion functionality.
- Keep all memories, face recognition data, learned habits and settings.
- Keep purchase, privacy and data export options reachable.
- Restore everything immediately upon purchase.
- Support restoring a previous purchase.
- **Never delete user data because a trial expired.**

This replaces the earlier plan, where only advanced features locked and he kept greeting the family.

- His face can stay visible, resting quietly. **Camera and microphone are off.**

## Approved details
- The seven days start when Tolliver is fully set up and ready to converse, not at download.
- Day 5 means 5 full days used and 2 left. The trial ends after 7 full days.
- Speak a reminder only when someone is there and he is not in the middle of a conversation. Never cut off a reply or end the trial mid-sentence.
- Record that each message was spoken, so a restart or an update cannot repeat it. After the day 7 message, a quiet screen shows the choices.
- **Paid users keep full offline functionality with no periodic internet check.** Once a purchase is confirmed it is remembered on the phone, and a missing connection never locks out an owner. Internet is needed only to buy, or to restore on a new or reset phone.
- The price in the day 7 message should come from Google Play when it can, because it differs by country and may change.
- Purchase and restore use Google Play Billing with one permanent (non-consumable) product. Donations stay separate and never unlock anything.
- Existing testers must not find the app suddenly locked after an update.

## Must exist before any licensing work
**Accessible memory export and restore.** Neither is there today: export is voice only ("export brain"), and an exported file cannot be loaded back in.
- Clear, large buttons that work by touch as well as by voice, and stay reachable while he is paused.
- Restore shows what is in the file and asks before changing anything. A bad or interrupted file must leave current memories untouched.
- **Face recognition data is sensitive (approved by Patrick: optional, encrypted, password protected).** Leave it out unless the person chooses to include it, and then only in a file protected by a password they set. Say plainly what the file holds. API keys are never exported.
- Say clearly before saving that a forgotten password cannot be recovered.
- Today's export holds facts and people's names in a plain, unencrypted file. It does not hold face recognition data, only names, dates and counts. The new version should offer password protection for the whole file.

## Facts to respect
- **Uninstalling erases his memories.** They are deliberately kept out of cloud backup, for privacy. "Everything I've learned about you will be here when you return" is true only while the app stays installed, so the ended-trial screen says so plainly and offers export.
- Restoring a purchase brings back access, not memories. Memories come back from an exported file.
- Google Play refuses the current app ID (`com.example...`), so that comes before any purchase work.

## Order of work, when Patrick says go
1. Accessible export and restore. 2. Permanent app ID and the other Google Play basics. 3. Trial, purchase and restore. 4. Brain packs.

## Tests it must pass
Full access through day 7. One reminder only, across restarts and updates, with the right time left. Camera and microphone really off while paused. Nothing deleted at expiry. Purchase unlocks at once. Restore works after a reinstall. An owner stays unlocked offline, indefinitely. Switching brains, or a brain failing, loses no memories. Test builds never lock. Changing the phone's clock neither locks out an owner nor crashes the app. Export and privacy work while paused.
