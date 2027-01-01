# Tolliver on Google Play: closed beta

Last updated: December 31, 2026. **Current file: bundle 1024 (end of this page). 1023 is live in closed testing until it is replaced.** Nothing here has been uploaded or published by Claude. Publishing needs Patrick's approval.

## Package ID: confirmed
Play Console shows the Tolliver draft as **`com.scoutface.scout`** (Patrick's screenshot, December 28, 2026). The Play build now uses it. My earlier guess, `com.lippyrobotics.tolliver`, was wrong; bundles 1008 and 1009 carry it and must not be uploaded. People do not see this name in the app, only in the store web address.

**Check before the first upload:** has any file ever been uploaded to this draft (Test and release > Latest releases and bundles)? If yes, Google expects the key that signed it, and the upload key would need a reset in Play Console. The next version number must also be higher than any already there.

## Face recognition model: replaced
The old model's license was not safe for a paid app, so it is gone. Tolliver now uses **AuraFace v1** by fal: Apache 2.0, and its maker says it was trained on commercially and publicly available data so it can be used commercially. The maker does not publish the list of training photos, so that is their word, not something we could check. Credits rule in general: listing a file in the credits is enough for MIT and Apache licenses, never for "non-commercial" ones.

Conversion: `onnx2tf` 1.28.8, then TensorFlow Lite 2.19 with default 8-bit weights. Matching levels and measurements: `ScoutFaceMatch.kt`.

## Build and check
```
export PLAY_KEYSTORE=<private repo>/play-signing/upload.p12 PLAY_KEYSTORE_PASSWORD=<private>
./gradlew testDebugUnitTest bundlePlay -PtrialVersion=<higher every upload>
scripts/check_play_bundle.sh <bundle.aab> <bundletool.jar> 74E4A4E3A223106322A750729E2B20007E111DCCAA01D357A05DB38799FB1FF4
```
Upload only when it prints READY. Choose Google-managed app signing (Play App Signing).

## Already in the Console (screenshot, December 28, 2026)
A Tolliver draft exists, not submitted. The content rating there is from before the safeguards: redo it with the answers below. Filled in: listing, content rating, audience 13 and older, ads, data safety, health, category Productivity. The privacy link goes to patevan9.github.io.

Needs changing before review:
- Privacy page: live at `https://lippyroboticslabs.com/lippyrobotics.github.io/privacy.html`, dated December 28. It needs the December 29 text (the "What is this?" and sharing paragraphs changed for Report a Reply). Put this exact address in the Console.
- Audience: 18 and over is safer, because Gemini keys are for adults.
- Check Data safety against the answers below.

## Play Console steps
1. Open or create Tolliver: App, Free. (Google does not let a free app become paid later. The planned $19.99 unlock would be an in-app purchase, so Free is right.)
2. Use the privacy address above.
3. Fill in App content with the answers below, then the store listing.
4. Testing > Closed testing: create a release, upload the bundle, add tester emails, send for review.
5. If the Console asks for it: newer personal accounts need 12 testers opted in for 14 days in a row before a public launch. The Console says whether this applies.

## Store listing (draft)
- **Name:** Tolliver: AI Companion
- **Short:** A friendly companion with an expressive face who works offline.
- **Full:**

  Tolliver is a friendly companion who lives on your phone. He has an expressive face, looks at the person he is talking with, remembers what you teach him, and works without the internet.

  - Talk with him: say his name and ask a question or just chat.
  - He remembers: names, facts and people you introduce.
  - Private by design: no account, no ads. His memories and face data stay on your phone.
  - Works offline: his brain downloads once, about 1.1 GB, so use Wi-Fi.
  - Optional online features: weather, and cloud AI with your own Google Gemini key. Off until you agree.

  This is a free beta. Tolliver can make mistakes. He is a companion, not a source of medical, legal or emergency advice.
- **Category:** Lifestyle. **Contact:** lippytechlabs@gmail.com
- **Still needed:** a 512x512 icon, a 1024x500 banner and phone screenshots.

## App content answers (draft; Patrick checks and submits)
- **Ads:** no. **Login needed:** no. **In-app purchases:** no (beta).
- **Target age:** 18 and over. Gemini keys are for adults, and it avoids the children's app rules.
- **AI-generated content:** yes, a chatbot. Reporting: Settings > Privacy & Data > Report a Reply. It sends from inside the app, through a Google Form.
- **Content rating (bundle 1013):** category "All other app types", if offered. Exact Console wording not checked; match by topic.
  - Violence: yes, mild and fictional, in words only (adventure and spooky stories). Graphic or gory: no. Violence as the main purpose: no.
  - Fear: yes, mild ghost stories. Sexual content or nudity: no. Hate or discrimination: no.
  - Bad language, including moderate or strong: yes for 1013. Tested December 30 on the offline brain: he refused to swear in most of 12 tries, but repeated the f-word when told to, and explained a swear word. No swear-word filter. Gemini not tested for this.
  - Alcohol, tobacco, drugs: yes, information in conversation. Does not encourage use.
  - Gambling: no. Digital purchases: no.
  - Users can talk to or share content with each other: no. Shares location with other users: no. Web browser or search engine: no.
  - AI-generated text: yes. Safeguards and Report a Reply are in the app, but AI output cannot be fully controlled.
- **Health / financial / government / news:** no.
- **Data safety:** data is collected or shared: yes, because some leaves the phone.
  - Approximate location: weather, optional, sent to the National Weather Service.
  - Other in-app messages: cloud AI, optional, sent to Google when the user turns it on.
  - Other user-generated content: a reported reply and note, optional, collected through Google Forms only when the user taps Send. Purpose: app functionality and safety.
  - Device information and diagnostics: Google ML Kit. Check Google's ML Kit disclosure page when filling this in.
  - Voice: handled by the phone's speech service, which may be online.
  - Sent encrypted: yes. Deletion: Reset Memory in the app; for a reply report, email us.
  - Face data, memories, calendar and pictures stay on the phone, so they are not "collected".
- **Permissions:** camera (see and recognize people), microphone (talk), approximate location (weather), calendar (read only, off by default).

## Message for testers (draft)
> Thank you for helping test Tolliver! Use Wi-Fi for the first start: he downloads about 1.1 GB. He needs a fairly recent Android phone with a camera. Please tell us: did he hear you, look at you, and remember things? Did the phone get hot? Did anything stop working? Settings > Advanced & Support > Diagnostic Report sends us the details if you choose. Please don't tell him anything very private during the beta, and don't uninstall him if you want him to keep his memories.

## Known limits for the beta
- Memories in Tolliver New do not move to the Play version (separate app, no import yet).
- The bundle is for 64-bit ARM phones with Android 8 or later. The brain needs plenty of free memory; phones with little memory may struggle.
- On large and unfolded screens Android 16 would normally ignore his sideways layout. We use Google's temporary opt-out, which ends when Android 17 (API 37) must be targeted.
- Developer screens cannot be opened in the Play build: they are removed from its manifest. Their unused code is still inside.

## Bundle 1012 (December 29, 2026): replaced by 1013, do not upload
- Built from `883d487` (test 11 plus the AI-name pop-up removed). SHA-256 `e44be456dd88807b707eda2bebf4599f412af94ed619690991f067c1c6171a4f`, 90,225,842 bytes. 856 unit tests pass, checks READY, sent to Patrick in the chat. Patrick uploads it. The next upload must be 1013 or higher.
- Google's rule, checked December 29: personal accounts made after November 13, 2023 need 12 testers opted in for 14 days in a row before production.

## First closed test upload: bundle 1013 (December 30, 2026)
- Built from `f363ed6` (content safeguards). SHA-256 `4ca3f8a7632660cbec43216223fa53a9355d5f443cc3e38e70e973babee605c9`, 90,235,891 bytes. 866 unit tests pass, checks READY. Update test on the emulator: see HANDOFF. The next upload must be 1014 or higher.
- Tested on the real offline brain (about 35 questions) and real Gemini (about 35 calls, until the free limit). Gemini refusal handling is unit tested, not seen live.

## Data safety audit of bundle 1013 (December 30, 2026): use this over the older draft above
Checked in the finished bundle and source. No code changed.
| Type | Collected | Shared | Ephemeral | Required? | Purpose |
|---|---|---|---|---|---|
| Approximate location | yes | yes (cautious) | no | optional | App functionality |
| Other in-app messages | yes | yes (cautious) | no | optional | App functionality |
| Other user-generated content | yes | no | no | optional | App functionality |
| Diagnostics | yes | no | no | required | Analytics |
| Device or other IDs | yes | no | no | required | Analytics |
| Voice, app interactions, everything else | not declared | | | | |
- Verified: no advertising ID permission or library; our own connections all use https; location and Gemini need the consent screen; our code never records audio.
- Not verified: the full ML Kit and Data safety help pages (blocked here), and what the phone's speech service sends.

## Bundle 1021 (December 31, 2026): ON HOLD, do not upload
- Patrick: "he is working great", asked for the closed testing file. Built from `5599cc4`. SHA-256 `9974aded55c0cb4296bdbc7c4ded9a752769cd610945c97ea919d476cb1f5af5`, 90,346,823 bytes. 912 unit tests pass, checks READY. Sent in the chat; Patrick uploads it. Next number 1022.
- Permissions, build settings and in-app legal text are identical to 1013, no audio recording code, no new web addresses: the content rating and Data safety answers above still apply.
- Off in this build: donation links, developer screens, the pop-up naming the brain.
- Emulator: all 10 reset, report and update jobs pass. mend-13 and brain-14 ended with the emulator dying; brain-13 was still running. Face-drawn checks in those jobs pass and fail at random on every version. No app crash logged.
- **Not confirmed: the offline brain on Patrick's phone in airplane mode.** Asked twice.
- Release notes: "First closed test of Tolliver, a friendly companion who works offline. Please use Wi-Fi for the first start: his brain is about 1.1 GB. Say hello, ask him questions, and introduce yourself. Tell us what works and what doesn't."

## Bundle 1023 (December 31, 2026): current
- Asked for by Patrick after Test 22. Built from app code `a99b1cb`, the same as Test 22. SHA-256 `6d43b5d40cbb94ddc2c6cf9935d22e25179d18408f4613ee919d1a4e4713c4e9`, 90,350,424 bytes. 918 unit tests pass, checks READY. Sent in the chat; Patrick uploads it. Next number 1024.
- Permissions, build settings and legal text unchanged since 1013, so the content rating and Data safety answers still apply. Release notes: use the ones under 1021.
- Emulator: all 10 reset, report and update jobs pass; the 3 offline brain jobs fail because the emulator dies, as on every version. The offline brain answered on Patrick's phone in airplane mode (Test 20).
- Patrick did not report Test 22 results in detail before asking for this file.

## Bundle 1024 (January 1, 2027): current, replaces 1023
- One change: he speaks and listens right after the first brain download. App code `277a5d9`. SHA-256 `72d88da1464d447eefc27c1b9859f2df598bd201194eab658eeeefa25e2e62c5`, 90,350,540 bytes. 919 unit tests pass, checks READY. Patrick uploaded it to closed testing on January 1; Google approved it and it is available to closed testers. Patrick reported 16 testers. Next number 1025.
- Emulator: 9 of 10 reset, report and update jobs pass. In the tenth the emulator died before the memory restore; the other four copies of that job pass. The 3 offline brain jobs fail because the emulator dies, as before.
- The first start after a download has not been seen on a phone with this fix. Permissions and legal text unchanged, so the Console answers still apply.
