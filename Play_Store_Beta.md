# Tolliver on Google Play: closed beta

Last updated: December 28, 2026. Nothing here has been uploaded or published. Publishing needs Patrick's approval.

## Confirm first (cannot be changed after the first upload)
The bundle uses the ID **`com.lippyrobotics.tolliver`**, matching the published apps `com.lippyrobotics.rollabop` and `com.lippyrobotics.recipearl`. No public Tolliver page exists, so a draft can only be seen in Play Console. **Patrick must confirm what the Console shows.** If it already has another ID, change the one line in `app/build.gradle.kts` and `scripts/check_play_bundle.sh`, then rebuild.

## Settle before Tolliver is sold, best before outside testers
**Face recognition model license.** Records say `MobileFaceNet.tflite` is InsightFace trained. InsightFace's published models are for non-commercial research only. The exact source of our file is not recorded. Find the source and its license, get permission, or replace the model. A replacement means everyone must be introduced again.

## Build and check
```
export PLAY_KEYSTORE=<private repo>/play-signing/upload.p12 PLAY_KEYSTORE_PASSWORD=<private>
./gradlew testDebugUnitTest bundlePlay -PtrialVersion=<higher every upload>
scripts/check_play_bundle.sh <bundle.aab> <bundletool.jar> 74E4A4E3A223106322A750729E2B20007E111DCCAA01D357A05DB38799FB1FF4
```
Upload only when it prints READY. Choose Google-managed app signing (Play App Signing).

## Play Console steps
1. Open or create Tolliver: App, Free. (Google does not let a free app become paid later. The planned $19.99 unlock would be an in-app purchase, so Free is right.)
2. Put `privacy.html` on lippyroboticslabs.com as `/tolliver/privacy.html` and give Google that link.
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
- **Category:** Lifestyle. **Contact:** lippyroboticslabs@gmail.com
- **Still needed:** a 512x512 icon, a 1024x500 banner and phone screenshots.

## App content answers (draft; Patrick checks and submits)
- **Ads:** no. **Login needed:** no. **In-app purchases:** no (beta).
- **Target age:** 18 and over. Gemini keys are for adults, and it avoids the children's app rules.
- **AI-generated content:** yes, a chatbot. Reporting: Settings > Privacy & Data > Report a Reply.
- **Health / financial / government / news:** no.
- **Data safety:** data is collected or shared: yes, because some leaves the phone.
  - Approximate location: weather, optional, sent to the National Weather Service.
  - Other in-app messages: cloud AI, optional, sent to Google when the user turns it on.
  - Device information and diagnostics: Google ML Kit. Check Google's ML Kit disclosure page when filling this in.
  - Voice: handled by the phone's speech service, which may be online.
  - Sent encrypted: yes. Deletion: Reset Memory in the app; we hold no copies.
  - Face data, memories, calendar and pictures stay on the phone, so they are not "collected".
- **Permissions:** camera (see and recognize people), microphone (talk), approximate location (weather), calendar (read only, off by default).

## Message for testers (draft)
> Thank you for helping test Tolliver! Use Wi-Fi for the first start: he downloads about 1.1 GB. He needs a fairly recent Android phone with a camera. Please tell us: did he hear you, look at you, and remember things? Did the phone get hot? Did anything stop working? Settings > Advanced & Support > Diagnostic Report sends us the details if you choose. Please don't tell him anything very private during the beta, and don't uninstall him if you want him to keep his memories.

## Known limits for the beta
- Memories in Tolliver New do not move to the Play version (separate app, no import yet).
- The bundle is for 64-bit ARM phones with Android 8 or later. The brain needs plenty of free memory; phones with little memory may struggle.
- On large and unfolded screens Android 16 would normally ignore his sideways layout. We use Google's temporary opt-out, which ends when Android 17 (API 37) must be targeted.
- Developer screens cannot be opened in the Play build: they are removed from its manifest. Their unused code is still inside.
