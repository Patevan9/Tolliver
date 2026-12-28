# Tolliver Cloud AI Plan

Last updated: December 28, 2026
Status: **Approved plan, not built.** Do not implement until Patrick says so. Stability, natural facial movement, responsiveness, battery and memory protection come first.

> Cloud AI is an optional assistant to Tolliver, never a replacement for his identity, memory, personality or local intelligence.

## Approved by Patrick
- Optional providers: Google Gemini, OpenAI, Anthropic Claude.
- People enter their own API key, choose a preferred provider, switch at any time, or stay entirely offline.
- API keys are stored securely.
- Any charges from the provider are the user's responsibility.

## What exists today
- Only Gemini works. Setup screens for OpenAI and Claude are written but hidden (`isAvailable = false`) because nothing uses those keys yet.
- New installs start offline. Cloud AI needs a key, the setting turned on, and internet.
- Keys are encrypted on the phone with a key held in the Android Keystore, and are left out of cloud backup. If encryption fails, the key is not saved.
- When Gemini is unavailable he falls back to his own offline brain.

## Privacy concerns to fix before launch
1. **More is sent than the app says.** The policy says "your voice queries will be sent". Each Gemini request actually carries:
   - the current question and recent conversation, up to 6 messages in all, which can hold names and personal details and anything Tolliver himself said back;
   - his name and personality instructions;
   - a habit summary: topics often discussed, and the first names of people often present at that time of day.
2. **Other people in the room** have not agreed to anything. Their words and names can be included.
3. **The welcome screen says "Your conversations stay on your phone."** That is true only while cloud AI is off.
4. **Free and paid keys are treated differently.** Under the Google terms found (October 2025), content sent with an unpaid key may be used to improve Google's products and be read by human reviewers. OpenAI and Anthropic say API content is not used for training by default and is normally kept up to 30 days. These terms change: check the live pages before launch and link them, rather than promise anything on a provider's behalf.
5. Camera pictures and face data are not sent. Keep it that way.

## Suggested details (Claude's, not yet approved)
- Send only what the question needs. Leave out the habit summary and people's names unless the person turns that on.
- Before cloud AI is first switched on, and again when switching provider, show one plain screen: what is sent, to whom, that charges may apply, and that it can be turned off.
- One clear "Stay offline" switch that always wins. A small sign shows when an answer came from the cloud.
- Switching provider changes nothing about him: same name, memories, personality and rules. Facts are saved only by his own memory system, never because a cloud reply said so.
- Personal-memory questions keep being answered on the phone, as now.
- If a provider fails or runs out, he uses his own brain. He never silently sends the question to a different provider.
- Removing a key deletes it. Keys never appear in exports, logs or diagnostic reports.
- Update the privacy policy, terms, welcome screen and Google's Data Safety form together with this work.

## Tests it must pass
Offline means no cloud request at all. Same identity and memories on every provider. A wrong, expired or unpaid key gives a plain message and the offline brain takes over. No key in any export, log or report. Nothing sent beyond what the screen says.

## Kept alongside this
Behavior learning and improvement suggestions stay approved for after launch, as designed in `Scout_Master_Summary.md` section 16: he suggests, the person picks Approve, Not now or Never suggest this, and nothing changes without approval.
