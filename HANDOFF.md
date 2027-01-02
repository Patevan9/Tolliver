# Tolliver: Finish Mode Handoff

**Branch:** `claude/youthful-ride-y8pb92` (not merged to `main`; merging needs Patrick's approval)
**Last updated:** 2026-12-30

Read this first when resuming. It is updated at every checkpoint.

## Goal
A stable APK Patrick can install on a Galaxy Fold 7 and use every day.

## Done on this branch
| Area | Change |
|---|---|
| Open PRs | #91, #92, #93, #94 combined here. #88 skipped (old "Patevan" rename, replaced by #91). |
| Face | Restyled to Patrick's reference video: lighter background, bright eyes, dark slim brows, curved lids that fully close, one warm mouth for resting and talking. |
| Eyes | Look at the person who is talking (`ScoutSpeakerFocus`: moving mouth + voice heard). Keep eye contact while he speaks. Respond in about half a second instead of two. |
| Friendlier | Smiles when greeting. Warmer, more direct instructions for both brains. |
| Smarter offline | He now sees the last two exchanges. Before, he saw the current question twice and nothing before it. |
| **Data loss fix** | "Don't forget Diana's birthday" used to delete her saved face. Only a direct "forget <name>" does now (`ScoutForgetCommand`). |
| Everyday remarks | "My wife is cooking" is no longer saved as her name; "pick up my son from school" no longer triggers "say that a different way". |
| Name | An untouched old default ("Scout"/"Patevan") becomes Tolliver on update. A name the owner chose is never changed. Settings shows the same name he uses. |
| Fold | Opening/closing the phone no longer restarts the app, the chat, or the 1.1 GB download. Camera restarts for the new screen. |
| Download | Retry after a bad file no longer hangs. Backing out closes cleanly. The spare 1.1 GB copy is removed after it checks out. |
| Crashes | Safe shutdown of face recognition, late camera results ignored after closing, speech callbacks moved to the main thread, stuck boot speech no longer blocks listening. |
| Timing | Test-only timings restored to the documented real ones: quiet-company remark 75 min, "welcome back" after 10 min away. |

## Decisions
- "Who is talking" steers the eyes only. It never identifies anyone and nothing is stored.
- Face recognition itself is unchanged and still uses the largest face.
- No architecture rewrite. New logic is small, separate and unit-tested in `brain/`.
- Database tables are unchanged, so updating keeps memories.

## How to test
- Fast unit tests: recipe in `CLAUDE.md`.
- GitHub: **Android Debug Build** (compile, all unit tests, package ID and signing certificate) and **Device Smoke Test** (emulator: update over `main`, memories survive, fold/unfold, first run). Script: `scripts/device_smoke.sh`.

## Installing safely
- Never uninstall the current app to get past an install error: uninstalling erases Tolliver's memories.
- Package: `com.example.scoutface`. An update only installs if it is signed with the same key as the app already on the phone.
- Building this branch in the same Android Studio that built the installed app uses the same key and keeps memories.

- December 28, 2026: Patrick says the Fold 7 copy came from a downloaded APK. Where from is not confirmed. GitHub builds each use a throwaway key (two runs showed different certificates), so if it was one of those, no later build can update it.
- **Owner requirement (December 28, 2026):** Patrick cannot use the PC much. Delivery must be: tap a link on the phone, install, test. Do not hand back Android Studio steps.
- So the build has a `trial` type: app name "Tolliver New", ID `com.example.scoutface.trial`. It installs beside the current app, which stays untouched. It starts with no memories.
- Its lasting key is in the private Tolliver-Cleanup repo, branch `claude/youthful-ride-y8pb92`, folder `trial-signing` (Patrick approved, December 28, 2026). Never copy it here and never regenerate it. Certificate SHA-256 starts `1A:9A:33:BD`.
- To publish (approved): change `release/trial.txt` and push; `trial-release.yml` makes a hidden draft with an unsigned APK. Download it, sign with `apksigner` using that key, and write `release/signed/` (`tail.bin` = the signed file after the bytes it shares with the unsigned one, `release.json` = tag, name, hashes). Pushing that runs `trial-publish.yml`, which joins, verifies and publishes. App files cannot be uploaded straight from the cloud session.
- "Export brain" shares facts and names as a file. It does not include face data, and there is no import yet.

## Test results
- Local `brain/` tests: 700 pass.
- GitHub build + all unit tests: green at `96ace4c`.
- Emulator, update test (`64418bb`): all pass. Installs over `main`, taught memory survives, default name becomes Tolliver, survives fold sizes, no crashes.
- Emulator, brain test (`be2dfcb`): download resumes after reopening, file verified, brain loads on Android 13, 14 and 15, main screen opens. Then the emulator program itself core-dumps about 15 s later. The previous version does the same, with and without a camera, so it is an emulator fault. Long-running use can only be tested on a real phone.
- Emulator, `caf09d0`, Android 13 and 14: closed mid-download, internet cut 25 s, download recovered, file verified, brain loaded, face drawn folded and unfolded, camera started, no app crash. Then the known emulator core dump.
- GitHub secrets cannot be written from the cloud session (proxy refuses). Asked Patrick about keeping the trial key in the private Tolliver-Cleanup repo; no answer yet. Patrick has approved putting the trial APK on the public releases page.
- Emulators running the normal arm64 build crash in translated code, old and new versions alike; use the x86_64 test copy.

## Exact next step (closed beta)
Details, answers and drafts: `Play_Store_Beta.md`.
1. Package ID confirmed: `com.scoutface.scout`. Patrick checks whether the draft already holds an uploaded file (see `Play_Store_Beta.md`).
2. Patrick tries test 9 on the Fold: welcome pages, Settings screens, movement, camera, memories kept.
3. Patrick replaces the privacy page with `privacy.html`, then uploads the bundle. Screenshots, icon and banner still to make.

## Not verified without a real phone
Camera eye tracking, who-is-talking accuracy, microphone and voice, face recognition, speed and battery on the Fold 7, and real folding.

## Open questions
- None traced to code right now. The "pick up my son from school" loop is fixed (it was mistaken for teaching).

## Tolliver New releases
- Test version 1 (`tolliver-new-1`, December 28, 2026): published. Patrick installed it on a phone and said "It's good", and asked for the whole face to turn like the example video.
- Test version 2 was never published: Patrick saw the preview and could not tell the head turn from before.
- Test version 3 (not published): much stronger head turn, plus up, down and all four corners (`brain/ScoutHeadTurn.kt`, used by `ScoutFaceView`). Tuning: `MAX_TURN_DEGREES`, `MAX_LEAN_DEGREES`, `MAX_TILT_DEGREES`, `DEPTH`, and `headTau` in `ScoutFaceView.updateLife`.
- Publishing is on hold. The cloud session is not allowed to create, edit or delete releases; `trial-release.yml` and `trial-publish.yml` do it through GitHub Actions. Do not change `release/trial.txt` or `release/signed/` (that starts them) until Patrick says yes. An unused hidden draft, `tolliver-new-2`, is left over.
- Brain download damage: twice on an Android 13 emulator (`be2dfcb`, `486bc41`) the download finished at full size with wrong contents. The `caf09d0` failed-download guess did not explain it and the cause is still unknown. `brain/ModelRepair.kt` now finds damaged 8 MB pieces with `assets/brain_pieces.txt` and re-fetches only those; the full SHA-256 check still decides. If the model file ever changes, regenerate `brain_pieces.txt` along with `MODEL_SHA256`. The version on Patrick's phone (test 1) does not have this.
- Emulator, `6f0a70e` (nine directions, self-repair): a deliberately damaged brain file was mended and loaded past the hash check; face drawn on Android 13 and 14, no app crash logged. Three face checks still read FAIL. Pictures printed in the log explain the Android 14 one: his face is there, dimmed behind Android's own "full screen" tip and a system prompt. Others were a blink and a black change of screen. In the `mend-13` job the emulator died during the unfolded picture. `486bc41` failed the same check without pictures, so it probably had the same cause.
- Test version 3 is ready to build, sign and publish once Patrick approves the publishing route.

## Checkpoint: body language (December 28, 2026)
- Patrick reports that Tolliver loads and answers on the phone (test version 1).
- `brain/ScoutBodyLanguage.kt`: nods while someone talks to him, phrase accents, brief glances away in long replies, leans, looking around when alone, blinks on long gaze shifts. All randomly spaced and small; background talk alone earns no nods. Tuning constants are in that file, plus `BODY_LEAN_DEGREES` and `NOD_EYE_HOLD` in `ScoutFaceView`.
- Fixed in `ScoutFaceView`: brows and mouth snapped when listening or thinking changed (the microphone restarts often), and three animations ran by frame count, so they were faster on a 120 Hz screen.
- `MainActivity` now tells the face when a voice starts (`setHearing`) and whether a face is in view (`setPersonPresent`).
- GitHub storage: test artifacts are kept 3 days instead of 14. About 800 MB of older ones expire on their own.
- Delivery plan: build and sign in the cloud session and send the APK to Patrick directly in the chat. This needs `dl.google.com` allowed in the environment. No GitHub release is involved.

## Checkpoint: Tolliver New test 3 (December 28, 2026)
- Built from `3d08517` in the cloud session, signed, and sent to Patrick in the chat. No GitHub release used. There is no public test 2.
- versionCode 1003, SHA-256 `7d917a910906b6f2f57850b5a1e79257d3c30e7d83855252d6b0baa98b8d0e94`, 61,065,643 bytes. Same package, signing certificate and permissions as test 1, so it installs as an update.
- 783 unit tests pass (0 skipped). GitHub's own build and the update test pass. The three long emulator jobs failed: the emulator itself died, and one picture check hit blinks and a system prompt. No app crash was logged. Behavior over long use is only testable on the phone.
- Building here: work in a separate clone, delete `gradle/gradle-daemon-jvm.properties` there, and swap `mavenCentral()` for Google's mirror `https://maven-central.storage-download.googleapis.com/maven2` (the usual hosts return 429). `ANDROID_HOME=/opt/android-sdk`, `./gradlew testDebugUnitTest assembleTrial -PtrialVersion=N`. Never commit those two edits.
- **Next APK must use trialVersion 1004 or higher.** The GitHub trial workflow numbers itself from its own run count, so check it would be higher before ever using it again.
- Next: Patrick's phone feedback on test 3 (movement amount, long use, heat and battery).

## Checkpoint: eye contact (December 28, 2026)
- Patrick on test 3: movement is just right (do not change its amount). Fault: he looks to the right instead of at the person.
- Likely cause: gaze was measured from the camera, which sits at the screen's edge because the app always runs sideways. Worked out for a person straight in front: 14 to 29% off centre, 4 to 7 degrees of head turn.
- Fix: `brain/ScoutEyeContact.kt` measures from the middle of his face, using the camera hole's real position and the person's face width as the ruler, then slowly settles on a single person (absorbs a tilted phone, up to 0.35 of the half picture). With several people he does not settle.
- Going out as test 4, versionCode 1004.
- Test 4 built from `4caacd3`, signed with the same certificate, sent to Patrick in the chat. 61,065,643 bytes, SHA-256 `235c9cfc5ef806184acb187340d4288de2a6f52c2dad00d8912ea209d84af267`. 792 unit tests pass. **Next APK: trialVersion 1005 or higher.**
- Not yet confirmed on a real phone: that he now looks straight at Patrick, folded and unfolded, and with the phone turned either way round.

## Google Play readiness (checked December 28, 2026)
Patrick confirmed test 4: he now looks at them. Not ready for Play Console yet. Needed first:
1. Permanent app ID. Play refuses `com.example.*`, which covers `com.example.scoutface` and `.trial`. The ID cannot change after publishing. Patrick must choose; suggestion `com.lippyroboticslabs.tolliver`. A new ID is a new app, so memories in Tolliver New need a way across.
2. Target Android 16 (API 36). The app targets 34; new apps have needed 36 since August 31, 2026.
3. Payment. Nothing is built: no Google Play Billing, no trial clock, no lock. Plan decided December 28, 2026: free download, 7-day trial, then $19.99 once for lifetime access; no subscriptions, no advertisements, free future updates to the companion app, optional cloud AI through the user's own key. After day 7 without paying he pauses and all data is kept: see `Licensing_Plan.md`. **Patrick: do not implement or modify payment processing yet.**
4. Signed app bundle (AAB), open source credits screen, Data Safety form, store listing, public privacy policy link.
5. New personal developer accounts (after November 13, 2023) need 12 testers for 14 days in a closed test before going public.
- Emulator update test on `4caacd3`: the emulator vanished before the memory check, so that run proves nothing. Rerun started.

## Current focus (Patrick, December 28, 2026)
Stability, facial expressions and real-device testing. Payment and the other Play Store work wait until Patrick says so. The new welcome wording goes out with the next test APK (1005 or higher). `terms.html` here is new; the website copy has to be uploaded separately. Brain packs stay as optional one-time extras, documented in `Licensing_Plan.md`, not implemented.
Licensing and brain pack decisions are approved in `Licensing_Plan.md` but not to be built yet. Testing versions stay unrestricted. Memory export and restore come first when that work starts.

## Checkpoint: less drawing when he is nearly still (December 28, 2026)
- `ScoutFaceView.scheduleNextFrame` drew at the screen's full rate whenever the microphone was open, which is nearly always. Nearly still moments now use `CALM_TICK_MS`; talking, thinking, blinks, nods, turns and expressions keep every frame.
- Measured on a simulated 120 Hz screen: quiet listening 117 to 48 frames a second, alone 117 to about 67, turning to look about 105. Real heat and battery effect is not measured; it needs the phone.
- Goes out as test 5, versionCode 1005, with the new welcome wording.
- Test 5 built from `403a0b7`, signed with the same certificate, unrestricted, sent to Patrick in the chat. SHA-256 `b5b6b12779cee6339afac6df96639795e2e4c8abc219ee02b7bf9399734d530d`. 792 unit tests pass. **Next APK: trialVersion 1006 or higher.**
- Patrick asked about an approval "sandbox" for Tolliver's own suggestions. It is designed (Master Summary section 16, Scout Behavior Learning, after launch) but not built. Not started; Patrick has not asked for it to be built.
- Privacy point to review: `HabitLayer.getSummaryForGemini` puts habit topics and the first names of people often present into the cloud AI prompt when a user turns cloud AI on. The in-app privacy policy only mentions voice queries.
- Cloud AI decisions and the privacy concerns are in `Cloud_AI_Plan.md`. Approved, not to be built yet. Section 16 suggestions are retained for after launch.
- Focus order from Patrick: stability, natural facial movement, responsiveness, battery, memory protection.

## Checkpoint: memory protection (December 28, 2026)
- `9c479d5`: `MemoryGuard` + `brain/ScoutMemoryCopy` keep a checked copy of the facts and faces databases in `no_backup/memory_copy` and restore it if the original is damaged, emptied or lost. Made 10 s after opening, then hourly if changed. Deliberate forgetting discards the copy. Android's default was to delete a damaged database and start empty.
- Habits now save with `AtomicFile`.
- Cloud backup excludes the whole file and database folders. Before, habits (names), memory exports, awareness history and the weather location were not excluded.
- Settings, Reset Memory Layers now also clears `person_embeddings`; before, he could still recognise people after a reset.
- 801 unit tests pass. The new smoke step damages the memory file on purpose; **do not send test 6 (versionCode 1006) until that step has passed.**
- Open question for Patrick: Reset Memory Layers says it erases "learned memories", but it only erases faces. Facts, habits, conversations and journal stay. Erase them too, or change the wording?
- Smoke run `52381023178`, update job: all passed. The memory file was damaged on purpose on an Android 14 emulator and the taught fact came back.
- Test 6 (versionCode 1006), app code from `9c479d5`, same certificate and permissions, unrestricted, sent to Patrick in the chat. SHA-256 `e84772ea0721e640e7ceb30c24dd2761f3a43897fe6daf211be5c04a541ee2bd`. **Next APK: trialVersion 1007 or higher.**
- Waiting on Patrick: phone feedback (heat over 30 minutes, movement) and the Reset Memory question.

## Checkpoint: Reset Memory erases everything (December 28, 2026)
- Patrick approved: Reset Memory erases everything he has learned after a clear warning. Two steps in Settings, My Household. `MemoryReset` marks the reset and restarts the app; `ScoutMemoryErase` deletes the files before any memory is opened, and finishes an interrupted reset next time.
- Kept: his name, voice, settings, API key, offline brain, diagnostic history (it has its own Clear button).
- The smoke test presses the real buttons. **Do not send test 7 (versionCode 1007) until that has passed.**
- Smoke run `52392763918`: Reset Memory passed on Android 13, 14 and 15 through the real buttons (facts, habits file, export and safety copy present before; fact and export confirmed gone after; name kept; app restarted by itself). The update and damaged-memory job passed too. The brain and mend jobs were still running when test 7 was sent.
- Test 7 (versionCode 1007), app code from `3ff7c97`, same certificate and permissions, unrestricted, sent to Patrick in the chat. SHA-256 `54179f3c24f9ac1788a1d9a097c6573ff635198d342229868e6d995dc2043dac`. **Next APK: trialVersion 1008 or higher.**
- Waiting on Patrick: 30 minute heat check, movement, memories kept after the update.

## Test 8 and the first Play bundle (versionCode 1008, December 28, 2026)
- Privacy: online features stay off until the person reads what is sent and agrees (`OnlineConsent`), including people who had them on. Habits and names of people nearby no longer go to cloud AI. No face data is saved for strangers, and older saved copies are removed (`PeopleDb.onOpen`). One policy text (`LegalText`); `privacy.html` must match it.
- Android 16: targets API 36. `TolliverApp` keeps ordinary screens clear of the clock and camera hole. CameraX 1.4.2 (1.3.1 broke the 16 KB rule).
- Removed: battery-exemption prompt, storage permission, two library foreground-service permissions.
- Added: Report a Reply. Beta wording replaces trial pricing in the welcome pages; the pricing plan is unchanged in `Licensing_Plan.md`.
- `play` build type: permanent ID, own upload key (private Tolliver-Cleanup, `play-signing`), no developer screens or donation links.
- 804 unit tests pass. `scripts/check_play_bundle.sh` says READY.

## Test 9: new face recognition (versionCode 1009, December 28, 2026)
- Patrick asked for a face model that is safe to sell. AuraFace v1 (Apache 2.0) replaces `MobileFaceNet.tflite`.
- Measured on 812 public photos of 220 people with the app's own cropping: right person 96% at 0.40 with 6 wrong in a million; the old model 31% with 3,440 in a million at its setting. New levels live in `ScoutFaceMatch`; never reuse the old 0.65/0.72.
- `PeopleDb` version 5 clears old face data and keeps names. Everyone is introduced once more.
- App grows about 60 MB. The model opens in the background and slower phones check faces less often. Speed and heat on the Fold are not measured; the log line is "Face model ready".
- 808 unit tests pass. Play bundle check: READY.
- Emulator (`9ef89f7`): update passes, with a real old face list: name kept, old face data cleared, face model runs. Reset passed on Android 13 to 16 (`ee5726f`). One face took 1.3 to 2.2 s on the emulator, which is far slower than a phone; check the "Face model ready" line on the Fold.
- Test 9 sent to Patrick. Test 8 and the 1008 bundle are superseded.

## Fewer builds (owner request, December 28, 2026)
Do not make or send another APK for each change. Collect fixes, wait for Patrick's test 9 feedback, and send test 10 only when the batch is finished and checked. The Play bundle must be rebuilt with the confirmed ID, once, right before upload.

- Support email is `lippytechlabs@gmail.com` (owner request, December 28, 2026). In the source now; reaches the phone with test 10.

## Names and website (owner, December 29, 2026)
- The business name is **Lippy Tech Labs**: Patrick makes more than robotics. `lippyroboticslabs.com` is their own domain, bought before the name changed. It is correct; do not "fix" it.
- A separate Claude session handles the website. Do not edit the site from here. It needs `privacy.html` and `terms.html` from this repo, and the privacy page's final address goes into Play Console.

## Report a Reply now stays inside the app (December 29, 2026)
- Google Play wants AI replies reportable without leaving the app. Patrick approved a Google Form in the lippytechlabs account. Code: `ReplyReportSender`, `ScoutReplyReport`, `previewReplyReport` in `SettingsActivity`. Reaches the phone with test 10.
- Sends only reason, reply, optional note and app version, after an editable preview and a tap on Send.
- Success means Google's page says "response has been recorded". So in the form: do not delete or re-add questions, and leave the confirmation message alone.
- Tested: real sends worked with the app's own code. Offline and a missing form count as not sent. A closed form is not tested.
- `privacy.html`, `LegalText.kt` (dated December 29) and the Data safety answers match. The website needs this new `privacy.html`; earlier copies are out of date.

## Thinking hand: approved and built (December 29, 2026)
Patrick approved it for test 10, with a slightly higher thinking gaze (-20 to -32) and a small level, slightly sideways mouth.
- `ScoutThinkingHand` (pure, tested) decides when; `ScoutFaceView` draws one picture, `drawable-nodpi/thinking_hand.webp`, made by `design/thinking_hand.py`. `MainActivity` is unchanged, so listening, speaking and face recognition cannot be affected.
- Test 10 has it up after 2.5 s. Patrick (on test 10): too often offline. Now 6 s from the question, saved for test 11; his own "Let me think about that." at 5 s no longer restarts the wait, so the hand rises right after it. Rises in 0.7 s, down in 0.45 s, before the 0.65 s pause he already takes. It also lowers whenever he talks, such as the "still thinking" line.
- While he rests in the pose the face now draws at about 30 frames a second instead of the full screen rate, so a long think should cost less than before.
- Not measured on a phone yet: battery, heat, and the look on the real screens.

## Test 10 so far
Report a Reply inside the app, new support email, new privacy text, thinking hand. Build it only after Patrick's test 9 notes are in and fixed (version code 1010 or higher).

## Thinking hand: approved and in the code (December 29, 2026)
- Patrick approved the still of the new hand, then asked for it 15-20% larger. It is in the code at 17% larger: full round palm, three curled fingers, index under the mouth, thumb by the cheek, no arm. This replaces every earlier hand; do not bring back the forearm.
- On the folded screen a sliver of the palm passes the bottom edge. Patrick chose that. On the unfolded screen the whole hand shows.
- Rise, lower and wait times, and every other expression, are unchanged. 819 unit tests pass. Drawn by the real code at both Fold screen shapes, looking left and right.
- Not checked on a phone yet: battery, heat, and the look on the real screens.
- **Next:** Patrick's test 9 notes (faces, heat), fix those, then build test 10 once.

## Calendar answers (December 29, 2026, for test 10)
- Test 9 feedback: he said nothing was on the calendar, but a Google **Task** was. Android shares events only; tasks and reminders are not in its calendar store. Reading Google Tasks would need a Google sign-in and is a new data connection: not built, needs Patrick's approval, after the beta.
- Fixed: an empty answer now says he sees events only, not tasks or reminders. A failed read is no longer spoken as a free day. All-day events no longer land a day early (`ScoutCalendarDay`, 5 tests). 824 unit tests pass.
- Not checked on a phone with a real calendar yet.
- Patrick likes the final hand. Still waiting on test 9 notes for faces and heat.

## "And about your earlier question" (December 29, 2026, for test 10)
- Test 9 feedback: slow answers always began that way. After about 5 seconds he says "Let me think about that."; an answer arriving while he said it was treated as if another conversation had come between.
- Fixed: after his own thinking words the answer follows plainly. The line stays only when something else really was said in between. Two tests cover it; 825 unit tests pass. Not heard on a phone yet.

## Mouth stopping before he finishes talking (December 29, 2026, for test 10)
- Test 9 feedback. Two causes found in the code; which one the phone hit is not proven:
  1. The mouth follows word reports from the phone's voice. When those stopped early (or came as one long phrase) the mouth stayed shut. Now long words keep moving (`ScoutWordBeats`), and a silence over 1.2 s after the last movement, while he is still talking, hands over to the general talking movement at the same size. Normal pauses still close the mouth.
  2. Any speech over 45 s was called stuck: mouth stopped and listening reopened while he talked. Now only when the voice engine itself has stopped (`ScoutStuckSpeech`), or after 5 minutes.
- Reproduced with the real face code: before, 0% movement once word reports stopped; after, 100%. 836 unit tests pass. Not seen on a phone yet.

## Test 10 sent (December 29, 2026)
- `Tolliver-New-test-10.apk`, version code 1010, from commit `b372539`, trial key, SHA-256 `349ffc96dd8716cd4f1975e5d6ebeb5771a38dff0c49ad04aa4df6a9b7dd2ffe`. 836 unit tests pass; update smoke test passed on the same code. Same permissions, libraries and assets as test 9.
- Matching Google Play bundle 1010 (`com.scoutface.scout`) built and READY in `check_play_bundle.sh`. Not uploaded, not sent. If test 10 needs another fix, rebuild it with a higher code.
- Reset on Android 13: the emulator died before the reset step on this commit; rerun started. It passed on the commit before, and reset code did not change.
- brain-13, brain-14 and mend-13 still prove nothing: the emulator dies.
- **Next:** Patrick tries test 10 (hand, story to the end, calendar, faces, heat). Then the Play steps in `Play_Store_Beta.md`. Next version code: 1011.

## Planned: offline brain delivered by Google Play (Patrick, December 29, 2026)
- This was Patrick's plan from the start (see Play Asset Delivery in `MAIN BUILD PATH - ACTIVE.md`). They cannot keep the brain on GitHub forever.
- Google's "Play for On-device AI" (beta) delivers model files as AI packs: up to 1.5 GB per pack, 4 GB per app, downloaded at install, right after it, or on demand. The 1.12 GB brain would fit in one pack.
- For: no GitHub dependency, Google handles the download. Against: beta library, works only for installs from Play (test APKs still need GitHub), and the brain has to be part of every upload. Not confirmed that it suits a GGUF file.
- Suggested after the closed beta, before public launch. Design and approval still needed. Keep the GitHub `model-v1` release until Play delivery is proven.
- Brain upgrades: memories, people and settings live in their own databases, so a new brain file does not touch them. Today a new brain means an app update with a new file name, size and SHA-256, then one download. Two gaps to close first: nothing removes the old brain file (about 1.1 GB), and he cannot think offline while the new one downloads.

## Test 10 feedback fixed for test 11 (December 29, 2026)
- Heat: Patrick reports the phone did not heat up.
- "Tolliver... What do you see?" got no answer. From the code: speech recognition can hand over "Tolliver" alone, which was dropped as an unknown single word, and the question then arrived without his name. Now `ScoutNameCall` hears a bare name, he raises his brows and waits 15 s for the rest without speaking. His name split in two ("to liver") or only in the phone's other guesses now counts too. Likely cause, not proven on the phone.
- "I see one person" instead of the name: one look had to be 0.50 sure within about 2 s. Measured with one known picture: 84% of looks in good light, 31% in dim light. `ScoutWhoIsHere` now keeps the name between looks (at most 2 unclear looks, 15 s), and accepts two looks in a row of 0.45. Highest stranger score in that check was 0.40. Not measured on close relatives; the 0.08 gap between known people still applies, and saving new face pictures still needs 0.50.
- No "welcome back" after a few minutes away: it needed 10 minutes, any other remark blocked it for 20 minutes, and a blocked one could come much later. Now 3 minutes away counts, at most one welcome every 10 minutes, tried every 2 s for 45 s, dropped if they speak first. "There you are" added. Still silent from 10 pm to 6 am and when spontaneous comments are off. (Commit `032d66e` has this title but only touched a note; the fix is the commit after it.)

## Test 11 sent (December 29, 2026)
- Built from `7c78f75`, versionCode 1011, 121,952,998 bytes, APK SHA-256 `bd8d7740a889557f3eb5f0317d1801a7904e19fb2873fd997a5729a2fdd532c0`. Same certificate, permissions, libraries and assets as test 10 (only Android's generated speed profile differs).
- 856 unit tests pass. Matching Play bundle 1011 checks READY; not uploaded. Update smoke test passed on `b1acad8`; for `7c78f75` it was still queued when sent.
- Contains: hand after 6 s, bare name heard, remembers who is there, welcome back after 3 minutes. None of the four confirmed on a phone yet.
- Next: Patrick's test 11 notes, then the Play Console steps. Next version code 1012.

## Test 11 feedback (for test 12, version code 1012)
- Patrick asked to remove the small pop-up after answers that named the brain ("Gemini (online)", "Local AI (offline)"). Removed. The two pop-ups about erased memory and a broken voice stay. Which brain answered is still in the diagnostic log.

## After the beta
Patrick approved writing down the plan in `After_Beta_Plan.md`: renovate step by step, no rebuild. Not started, and not to start before the beta is done and they say so.

## Closed test started (December 29, 2026)
Patrick asked for the closed testing build. Bundle 1012 sent; details in `Play_Store_Beta.md`. Next: Patrick checks "Latest releases and bundles", uploads, updates the privacy page. Next version code 1013.

## Play Console status (December 29, 2026)
- Patrick checked: no file has ever been uploaded for Tolliver, so bundle 1012 and its upload key can be used as they are. ChatGPT is helping them through the Console steps.
- Live Terms page is from July 8: `https://lippyroboticslabs.com/lippyrobotics.github.io/terms.html`. Two paragraphs to change (Gemini only; free beta, then trial and one-time price), date December 28 to match the terms in the app. Text given to Patrick for Website Claude. The app needs no change.
- The December 29 privacy page is on the website's draft branch, waiting for Patrick to say "publish" to Website Claude.

## Content safeguards (December 30, 2026)
- `brain/ScoutSafety.kt`: shared rule in both prompts; checks before a question and after an answer; fixed replies for suicide risk, emergencies and low blood sugar. Gemini has safety settings, and its refusals no longer go to the offline brain.
- 866 unit tests pass. Bundle 1013 built from `f363ed6`, replaces 1012. Next version code 1014.
- Word checks catch clear cases only. They cannot catch everything.
- Next: Patrick redoes the content rating with the answers in `Play_Store_Beta.md`, and uploads 1013.
- Emulator update test for `f363ed6`: all checks PASS (memories survive, damaged memories restored, no crashes).

## Decision: keep bundle 1013 (December 30, 2026)
- Patrick chose 1013 for closed testing and to add no more features. Language question answered Yes. Profanity filter moved to `After_Beta_Plan.md`.
- Safety check tried on 664 ordinary test sentences and 2,377 of his own and test lines: none blocked or changed.
- The December 29 privacy page and December 28 terms page are live.
- reset-14 and report-14: emulator died on the first try, all checks PASS on the re-run. Reset also passed on Android 13, 15 and 16. The full offline brain in 1013 still needs a real phone.
- December 30, 2026: Patrick chose the official app icon. Saved in `design/icon/` with the plan for the next launcher icon update. Bundle 1013 is unchanged.

## Reported December 30, 2026: calling "Tolliver" gets no answer (test 11 or later code)
- Patrick: "no matter how many times I say Tolliver. He doesn't start talking till I say 'Tolliver, hello'."
- Cause found in the code, same in 1013: hearing only his name, he waits silently for 15 s by design (`ScoutNameCall`), with only a brief brow raise. "Tolliver, hello" is a greeting, so he answers. The name may also be reaching the phone's speech service late or misheard; not checked on the phone.
- Suggested smallest fix: a short spoken "Yes?" after the bare name, with a pause first so he doesn't talk over a question. Needs Patrick's go-ahead and a new build (1014).

## Test 14 and Play 1014 (December 30, 2026): name-call fix only
- Approved by Patrick as the one change after 1013. Built from `8c7ddc9`. 870 unit tests pass.
- A bare "Tolliver" now gets "Yes?" or "I'm listening." about 1.5 s after the voice stops, unless a question has begun. "Tolliver, Tolliver" counts as one call. No second answer within 4 s. His own answer is ignored if the microphone hears it, and is not saved in the chat history.
- The earlier brow raise was hidden because he was listening, so a bare call got no visible sign at all.
- Test 14 APK SHA-256 `b355a699057622ab7fe6f4faabc96b7662535d967dfa331f85775db3a17a3ca1`, sent to Patrick. Same key, permissions and native libraries as test 11. Compared with test 11 it also has the 1012 and 1013 changes (AI-name pop-up removed, safety checks).
- Play 1014 SHA-256 `981046f1a86d9ccfec5e8bb5049ce73606e82e42e4c46faf49a503336c22e31e`, READY. **On hold: do not send or upload until Patrick says Test 14 works.** 1013 stays the fallback. Next version code 1015.
- If he answers late: the phone's speech service may hold the name for up to 5 s of silence first (its wake setting). That wait was not changed.

## Test 14 feedback (December 30, 2026): not passed yet, 1014 still on hold
- "Tolliver, what time is it?" got nothing; "Tolliver? Tolliver? Tolliver? What time is it?" was answered. Cause not proven. Three candidates in the code: (1) the phone is asked to wait for 5 s of silence before handing over the words, and talking again restarts that wait; (2) the name was misheard, and without the name he stays quiet; (3) the microphone was between listening turns.
- The Diagnostic Report can tell them apart: each SPEECH line has the time, `wake=` and the number of letters (about 24 for the first try, 51 for the second, 76 for both together). No words are stored. Asked Patrick for it.
- No "welcome back" after "over 2 minutes": the limit is 3 minutes (`ScoutReturnGreetingGate.GONE_MS`), so he stayed quiet by design. Patrick to choose a shorter time.
- Nothing changed in the code.

## Diagnostic report read (December 30, 2026): the phone loses his name
- The report corrects the first guess: he is not waiting 5 s. Phrases reach him about 1 to 5 s after a listening turn begins. The one answered "Tolliver, what time is it?" came back in about 3 s.
- While waiting for his name, 17 phrases reached him and only 2 contained it. Several were 15 letters, the length of "what time is it" or "what do you see" without the name. (Some may be other talk in the room; no words are stored.)
- Name alone, 11:43:33 to 11:44:14: three turns ended in error 7 ("no match") and one gave a result that was dropped without a log line. `ScoutNameCall` was never reached, or not matched, so the test 14 fix had nothing to answer.
- Proposed, waiting for Patrick's go-ahead: (1) pass his current name, read from TruthDb, to the recognizer as `EXTRA_BIASING_STRINGS` (Android 13+, only a hint, the engine may ignore it); (2) turn on partial results and use the last one, only for his name, when a turn ends in error 7 or the final text lacks it (known offline-recognizer behaviour, not proven on this phone); (3) log one-word drops without the word; (4) "welcome back" after 90 s instead of 3 minutes.
- No code changed. 1014 stays on hold.

## Test 15 (December 30, 2026): catching his name when the phone drops it
- Approved by Patrick ("Anything that is better for the user"; users must not be forced to rename him). Built from `c4ff89f`, versionCode 1015. APK SHA-256 `28017bbb410c670e2f2533b64931772dec006c8273c1b7ccd7bdf1cfc4c9ef48`.
- His current name goes to the recognizer as a hint (Android 13+). Partial results are on, read only for his name (`ScoutEarlyName`). If the final words or a "no match" turn lost the name, he still counts as called. He can say "Yes?" before the turn ends once the voice has been quiet 1.3 s.
- The report now has `NAME source=final|early|no_match`, and dropped single words show as `too_short` with the letter count. No words.
- "Welcome back" after 90 s away (was 3 minutes).
- Not proven: whether the phone uses the hint, or whether its early guesses contain his name. The next report will show it.
- Not built: Play 1015. 1014 is on hold and outdated; 1013 is the fallback. If this fails on the phone, the next idea is a small on-device listener for his name (bigger job, ask first).

## Test 15 feedback and a measured option (December 30, 2026)
- Bare name: 2 misses, then caught on the 3rd try as `NAME source=no_match`, so the Test 15 rescue worked once. After "Yes" the question was heard and answered. The two misses were turns ending in error 7 with no usable guess of the name. Not logged: what the guesses looked like.
- Measured here (computer voices, not the phone, not Patrick): a built-in listener, sherpa-onnx keyword spotting with `sherpa-onnx-streaming-zipformer-en-2023-06-26` (Apache-2.0, trained on LibriSpeech; confirm its CC BY 4.0 credit line before shipping). Spellings TOLLIVER, TULLIVER, POLLIVER, POLIVER, TOLIVER, PULLIVER, threshold 0.25. New voices, light noise: 112 of 120 calls caught, 2 false alarms in 230 other sentences ("Paul over there...", "Gulliver..."). Heard about 0.5 s after the word. With heavy hiss only about half (59 of 120, at threshold 0.12).
- Cost: about 73 MB of model files plus the library, and more battery use (not measured on a phone). Any other name needs its own sound-alikes worked out.
- Not usable for a sold app: the 3 MB GigaSpeech listener, its recordings are for non-commercial research only.
- Open question: a question said in one breath with the name. The phone's recognizer would have to be given the saved sound (`EXTRA_AUDIO_SOURCE`, Android 13+, unproven on the Fold 7); otherwise he says "Yes?" and the question is asked again.
- Waiting for Patrick's decision. No code changed. 1013 is still the fallback.

## Test 16: his own ears for his name (December 30, 2026)
- While he waits to be called, a small listener in the app listens instead of the phone's speech service (`ScoutNameListener`, decisions in `brain/ScoutEars`). Works offline. The last 10 seconds of sound stay in memory and are never saved or sent by the listener. In a conversation the phone's speech service listens, as before.
- Name, then 1.1 s of quiet: "Yes?". Name with a question: the saved sound is handed to the phone's speech service (`EXTRA_AUDIO_SOURCE`, Android 13+), so the question need not be repeated. **Unproven on the Fold 7.** If the phone does not take it, he says "Yes?" and listens; after 3 failures and no success he stops trying.
- Hello, good morning, good night, goodbye, thank you and welcome back, said alone, still work without his name. "Hi" and "hey" alone, and "okay" and the like, only work through the hand-over.
- Only for the name Tolliver. Any other name, a phone with under about 5 GB of memory, a listener that fails to load, a too slow phone or 3 microphone failures: everything works as in Test 15.
- Trap found here: left alone through a quiet spell, the listener missed the first word after it (0 of 20). Its search is now started over during quiet (`ScoutEars.isResting`). Do not remove.
- Measured with computer voices, not the phone or Patrick: 33 of 36 first calls caught after quiet, 0 false wake-ups in 161 other sentences. One-breath questions recognized as questions: 29 of 32. "Hello" alone 12 of 16, "good morning" 13 of 16. Heavy background noise is weaker (earlier: about half).
- Cost: 73 MB model, about 34 MB of libraries, about 130 MB of memory. About 9% of one processor core here. **Battery on the phone: not measured.**
- The diagnostic report has `EARS` lines (never words): ready, name_alone, question, passed_on, understood, not_understood, not_taken, and `NAME source=ears`.
- Licenses in `assets/licenses/NameListener-LICENSES.txt` and Settings, Licenses.
- Before a Play build: check the bundle size, and read the Data safety answers again (no new data leaves the phone).

### Test 16 sent (December 30, 2026)
- Built from `70377bd`, code 1016, SHA-256 `d22cec1c...e559`, 206 MB. 886 unit tests pass. Same key and permissions as Test 15. No Play file built. 1013 is the fallback.
- On an Android 14 emulator the listener gave the same answers as on the PC, and the microphone started and stopped cleanly (`ScoutNameListenerTest`).
- The emulator died once in the update test, after the memory checks. Cause unknown. It then passed 4 of 4 times with the listener and 3 of 3 without. Watch for it.
- Not tested anywhere: the hand-over of a one-breath question, real voices, battery and heat.

## Test 16 failed on the Fold 7 (December 30, 2026)
- Bare calls: the listener noticed talking 4 times without his name (probably the first calls, not certain), then heard the name once.
- After that hit his "Yes?" came 22 s late. `answerNameCallIfQuiet()` waited because the phone's new listening turn reported speech, probably room noise. Once a turn has ended, he should answer at once.
- The hand-over (`EXTRA_AUDIO_SOURCE`) failed 5 of 5, each within about a second. Treat it as not working on this phone.
- The earlier measurements were too clean. Same listener with made-up echo and noise: 23 of 24 clean and near, 21 quiet voice, 11 with some echo, 1 with more echo. A lower threshold does not help, and the model's own text is too poor to use for questions.
- Proposal, waiting for Patrick: when somebody looks at him and speaks, the name is not needed. A short sound gets "Yes?", a question gets its answer. Uses the phone's own speech service, works with any name, and the listener (about 90 MB of download) can go. Risk: he may answer talk meant for somebody else while they look at him.

## Test 17: look at him and talk, no name needed (December 30, 2026)
- Patrick approved: whoever looks at him and talks is answered, and the Test 16 listener is removed. Code is Test 15 plus this.
- Rules in `brain/ScoutLookAndTalk`. A question from somebody looking at him is answered. Something short the phone cannot make out gets "Yes?" about 2 s after it ends. Works with any name. His name still works as in Test 15 when nobody looks.
- **Facing him is not the same as addressing him** (Patrick: most important, needs real-world testing). If the camera sees the mouth clearly still while a voice talks, he stays quiet, and does not give the "just say my name first" reminder either. If the mouth cannot be judged, questions are answered and other remarks are not. He cannot tell when somebody looks at him but talks to another person.
- The 22 s wait is fixed: room noise reported as speech no longer holds back "Yes?".
- After 3 calls that led nowhere in 3 minutes, he also wants to see the mouth move.
- Measured with computer voices and made-up rooms, and an assumed loudness scale: "Tolliver" 24 of 24 in each of 4 rooms (Test 16's listener: 1 of 24 in the worst), two other names 92 of 96, steady noise 0 of 96. Not measured: real mouths, the phone's real loudness scale, television.
- The report has `LOOK` lines (never words): `mouth` (12 or more is talking, under 5 is still), `room` and `voice` loudness. Tune with these.

- Sent December 30: built from `b1c999a`, code 1017, SHA-256 `569cbc10...f3a6`, 116 MB, same key and permissions as Test 15. 889 unit tests pass; the emulator update, reset and report jobs pass. No Play file built. Waiting for Patrick's phone test.

## Test 17 feedback and what is ready for Test 18 (December 30, 2026)
- Patrick: "he is working rather well." The part about staying quiet when it is not for him has not been reported on.
- Thinking hand: never seen at 6 s. Now 4 s (`e62353f`), Patrick's choice.
- He once said 7:30 in the morning in the afternoon, then was right. Likely cause, not proven without a report: only a few exact phrasings reached the clock, and anything else went to a brain that was never told the time. Now `ScoutTimeQuestion` catches the ordinary ways of asking, the offline brain gets the real time when a question mentions time (it stays on the phone), and Gemini is told never to guess it. No new data goes to Gemini.
- Patrick then asked for the welcome and the icon in the same build, to test everything at once. Each is its own commit.
- Welcome (`ScoutWelcome`): "Hi! I'm <name>." plus his wording, in place of the first face greeting. Said once per install, so people updating hear it once too. It counts only when spoken or stopped by a tap, and a failed voice tries again. Reset Memory does not bring it back. A new name in Settings is said back on returning to his face. Both use the normal speech path, so captions follow the setting.
- Launcher icon from the 1024 original: adaptive, round, themed one-color. His animated face is unchanged. Differs from the original by at most 2 of 255. Checked in circle, squircle, rounded square and teardrop drawings, not yet on a phone's home screen.
- Sent December 30: app code `982df13`, code 1018, SHA-256 `8b3149ea...5e0f`, 116 MB, same key and permissions as Test 17. 894 unit tests pass. No Play file built. Waiting for Patrick's phone test.
- Emulator: reset and report jobs pass. The update job passed 4 of 6 on the same app code. In the other 2 the emulator program itself exited (`emulator=0`) right after the memory file was damaged and he was reopened, so the restore was not checked there; no app crash was logged. Same thing happened once with Test 16. Cause unknown. The update job now runs 5 times side by side for this reason.

## Test 18 feedback: he called the user's son his own (December 30, 2026)
- Said "I see my son <name>", and when corrected, "<name> is my son. He's very dear to me."
- Cause, reproduced here with his real offline brain and stand-in names: he claimed the family in 6 of 30 replies, and in nearly every "is he your son". Three clearer wordings of the facts still gave 1, 4 and 6 of 30, and the best of them talked strangely, so the facts wording is unchanged. "Do you see my son" also went to the brain, which cannot see and said yes anyway.
- Fix (`ScoutFamilyTalk`, `ScoutVisionGate.asksWhatIsInView`): "he is my son" after he talked about him, "is X your son", "do you have a dog" and "your family" are answered by rule. Any "my son/wife/dog/family" from either brain is spoken as "your", except in stories, messages and quotes. Who and "do you see" questions go to the camera.
- Patrick, December 30: everything else in Test 18 is "perfect", and his son really was in view, so the face was right and only "my" was wrong.
- Not reproduced exactly: which words led to "I see my son". In Test 19.

## Slow to recognize, wrong name, things that are not there (December 30, 2026)
- Patrick on Test 18: mostly "I see one person", a chair and a dog that were not there, and once called Patrick by the wife's name though he may never have seen her.
- Wrong name, from the code (likely, not proven on the phone): after "my wife's name is ..." the next face he could not place, at any later time, was saved under that name. One dim look at the user was enough. From then on two names matched the same face, so he said neither, which also explains "one person".
- Fix (`ScoutIntroduction`): a plain statement saves no face. "This is my wife ..." waits 2 minutes, needs two clear looks that agree, and refuses a face that resembles anyone he knows (0.30; different people reach that 0.06% of the time in 812 photos).
- **Faces already saved wrongly are not repaired by the update.** Patrick must say "Tolliver, forget <name>", then introduce that person when present. Only the face is erased, not the facts.
- Objects (`ScoutSceneTrust`): measured with the app's own object model on 2,476 public photos. With a person in view, at the old setting 86 of 97 dogs and 43 of 109 chairs were wrong. Now animals need 0.9 (0 of 8 wrong) and things 0.8 (5 of 24 chairs wrong). He will miss more real things. Only what he says changed.
- Test 19 sent December 30: app code `b0aadcc`, code 1019, SHA-256 `52acc148...31eb`, 116 MB, same key and permissions as Test 18. Emulator: 9 of 10 jobs pass; in 1 of the 5 repeated update jobs the emulator program exited before the restore was checked, as before. No Play file built. Waiting for Patrick's phone test.
- In Test 19, together with the family fix. The first 1019 file (without this) was never sent. 906 unit tests pass.

## Not sure who it is (December 30, 2026, after Test 19)
- Patrick asked that he say "I see someone, but I'm not sure who it is" rather than guess. `ScoutWhoLine` holds the wording for one and two people.
- Guesses removed: the opening "I see <name>" greeting accepted a weak match (0.40, no gap to the second-best person), so it may also be where the wrong name was heard; a second face was called by a name still being introduced; "Who is this?" and "Do you recognize me?" went to the brain, which cannot see.
- **Test 20 sent December 30:** app code `1066a3e`, code 1020, SHA-256 `047e2fdc...d9f0`, same key and permissions as Test 19, 912 unit tests pass. Next number 1021, only when Patrick asks. No Play file built.
- Emulator on `1066a3e`: all 10 reset, report and update jobs pass. mend-13 mended the damaged brain, then the emulator died; brain-13 and brain-14 were still running when it was sent and have ended the same way on every version checked since Test 17. So the offline brain is only proven by use on a real phone. Always tell Patrick about these three jobs too.
- Patrick on Test 19: "He seems better", but tired of "I see <name> and a glasses". `ScoutManners` keeps clothes, glasses, jewelry, makeup and mobility aids out of everything he says he sees, and drops "a" before words like "food". In Test 20.
- After Test 20: the small "Gemini (online)" / "Local AI (offline)" pop-up is back at Patrick's request, in test builds only (`!BuildConfig.PLAY_BUILD`). The Play build must never show it. 
- **Play bundle 1021 sent December 31** from `5599cc4`; details in `Play_Store_Beta.md`. It replaces 1013. Next number 1022. Next: Patrick's Console steps, then 12 testers for 14 days in a row. Fix only real problems during the test.
- Left as is: "What's my name?" and "Who am I?" always answer with the main user's saved name, whoever asks; a dog he sees is called by the saved dog's name.

## Airplane mode and wrong name again (December 31, 2026, after bundle 1021)
- **Hold bundle 1021: do not upload.** Both problems below are in it.
- Patrick's phone in airplane mode: the offline brain answers. First real proof of it. But "Are you online?" went to the brain, which said yes. `ScoutOnlineQuestion` now asks the phone; the brain is also told the connection state when the question mentions it.
- Called Patrick by the son's name. Likely cause (not proven): Patrick's face saved under it before Test 19. Claude had only told Patrick to clear the wife's face. On public photos, one misfiled picture took wrong names from 0% to 9% and "not sure" from 6% to 61%.
- Also fixed: "I am <son>'s dad" was heard as "I am <son>"; "My name is <son>" renamed the main user; saying your own name did not remove your face from other names (`PeopleDb.removeMisfiled`); "I'm not <name>" did nothing (`ScoutNotMe`); he no longer adds pictures by himself when the face also fits somebody else.
- 918 unit tests pass. The database part is not covered by them: check it on the phone.
- **Test 22 sent December 31:** app code `a99b1cb`, code 1022, SHA-256 `be579321...aee7`, same key and permissions as Test 20. Emulator: all 10 reset, report and update jobs pass; mend-13 mended the brain, then the emulator died as before; brain-13 and brain-14 still running when sent. Next: Patrick's phone test, then a Play file, number **1023**, when Patrick asks.

## Play bundle 1023 sent (December 31, 2026)
- Details in `Play_Store_Beta.md`. Not uploaded or published by Claude. Next: Patrick uploads, sends a screenshot of Publishing overview before review, then 12 testers for 14 days in a row. Fix only real problems. Next number 1024.

## GitHub storage cleaned (December 31, 2026)
- The account's Actions storage hit 100% of 0.5 GB with a $0 budget. This branch's builds had stored 575 files, 4.8 GB. With Patrick's approval 560 were deleted; the 15 for `a99b1cb` (the code of 1023) were kept until they expire on January 3. Releases, `model-v1` and source untouched.
- On this branch: the debug APK is still built but no longer stored, reports and logs are kept 1 day, and emulator tests skip pushes that change only top-level documents. No test removed. `main` still stores the APK for 14 days until this branch is merged.
- GitHub says usage already counted this billing cycle does not go down after deleting. A failed upload step may just mean the quota is still blocked.
- Bundle 1023 is not on GitHub: Patrick has the copy sent in the chat.

## Closed test is live (January 1, 2027)
- Patrick uploaded 1023 to closed testing; Play Console says it is available to closed testers. Patrick is finding testers through the TestCircle app.
- Not yet confirmed: an install from the Play link, the brain download in the Play version, and how many testers have joined.
- Next: 12 testers joined for 14 days in a row, collect feedback, fix only real problems. Next number 1024.

## Silent and deaf right after the first download (January 1, 2027, found in 1023)
- Patrick installed 1023 from Play, let the brain download, turned on airplane mode at once: no greeting, microphone off. Later, with airplane mode off, he heard and worked well.
- Found in the code: after a first download "thanks for waiting" and the greeting are requested together. The first line's timer cleared the second line's slot, so neither was spoken, `isSpeaking` stayed true and the microphone stayed closed until the 45-second watchdog. Internet plays no part, so most testers would meet it on their first start. Fixed with `ScoutSpeechDispatchGuard.slotAfterDelay`; 919 unit tests pass. Not yet seen on a phone.
- Patrick's phone does not need internet to hear: it heard questions in airplane mode on Test 20, and on January 1 Patrick asked for Spanish in airplane mode and he answered in Spanish, so the offline brain can produce some. Phones without an offline speech pack will not hear offline.
- Bundle 1024 with this fix was sent January 1, see `Play_Store_Beta.md`. Next number 1025. Order of later work suggested to Patrick: closed test, split `MainActivity`, Claude and OpenAI, trial and purchase, Spanish. Nothing started.

## Now (January 1, 2027)
- 1024 is live in closed testing with 16 testers reported. Keep 12 or more joined for 14 days in a row; the Play Console Dashboard has the official count. Collect feedback, fix only real problems, build nothing without Patrick's approval.
- Waiting to hear: does a new tester get a hello right after the first download?

## Trial and purchase work begun (January 2, 2027)
- Patrick approved starting, and chose: at launch every tester gets a fresh 7 days, with free codes for those Patrick wants to thank (check Google's rules on codes); a reinstall restarts the free week and that is accepted.
- **Step 1, memory save and restore: sent to Patrick as Test 25 (trial app, code 1025, app code of `3c0cd9f`, SHA-256 `7b2e0b99...65e8`), not yet tried on a real phone. Not in the Play version.** 930 unit tests pass; the save and restore check passes on the Android 14 and 16 emulators; faces in a file are not covered by it. Next unused code: 1026. `MemoryFileActivity` (two big buttons, Settings > My Household, or "export brain"), `MemoryTransfer`, pure `ScoutMemoryFile` (always locked with a password, faces only if ticked) and `ScoutMemorySwap` (all or nothing, during a restart). The old unlocked voice export is gone. New emulator jobs memories-14 and memories-16.
- **When this ships:** the live privacy page must match `privacy.html` here (faces may now leave the phone inside a locked file the person saves), and the Data safety answers need a second look.
- Step 2: 7-day trial and $19.99 purchase, switched off for testers, tried through Internal testing. Before sales: Google shows a personal seller's full address publicly; Patrick needs a payments profile.

## First tester reviews (TestCircle, January 2, 2027)
- Three read so far, all kind, no crashes reported. Patrick approved five small fixes; they are in code, not in any build: larger Settings text; one start hint ("Say <his name> to start talking" and the swipe to Settings) that waits until nothing covers his face and stays 12 seconds (`ScoutStartHint`); setup button in normal letters (a Turkish phone made a dotted capital I); the spoken date always in English. People who already have the app will see the hint once.
- Seen, not changed: pop-up buttons are still all capitals, so a Turkish phone can show the same dotted I there.

## Approved next, in this order (December 30, 2026)
1. Name listener, Test 16. Finish and test this before the other two. Patrick approved building it.
2. First-time welcome, a separate change. Say once: "Hi! I'm [current name]. Whenever you need me, just say hello or call me by my name. You can even give me a different name in my Companion settings." After a rename in Settings, Companion, Robot Name: "From now on, you can call me [new name]." Name read at runtime, captions respected, not repeated at every start, and "hello" and custom names must wake him reliably.
   - If Test 17 succeeds, Patrick prefers this simpler wording (December 30): "Just look at me and say hello, or ask me a question. You can also call me by my name." Not built.
3. New launcher icon, a separate change, made from `design/icon/tolliver_icon_1024.png`: adaptive, round and themed monochrome. Keep the face, colors and proportions. Check different launcher shapes. His animated face in the app stays as it is.
