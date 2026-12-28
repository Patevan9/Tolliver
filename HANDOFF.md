# Tolliver: Finish Mode Handoff

**Branch:** `claude/youthful-ride-y8pb92` (not merged to `main`; merging needs Patrick's approval)
**Last updated:** 2026-12-27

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
- To publish (approved): change `release/trial.txt` and push. `trial-release.yml` makes a hidden draft with an unsigned APK. Download it, zipalign and sign with `apksigner` using that key, check the certificate, upload the signed APK, delete the unsigned one, then publish as a prerelease.
- "Export brain" shares facts and names as a file. It does not include face data, and there is no import yet.

## Test results
- Local `brain/` tests: 700 pass.
- GitHub build + all unit tests: green at `96ace4c`.
- Emulator, update test (`64418bb`): all pass. Installs over `main`, taught memory survives, default name becomes Tolliver, survives fold sizes, no crashes.
- Emulator, brain test (`be2dfcb`): download resumes after reopening, file verified, brain loads on Android 13, 14 and 15, main screen opens. Then the emulator program itself core-dumps about 15 s later. The previous version does the same, with and without a camera, so it is an emulator fault. Long-running use can only be tested on a real phone.
- Emulator face check (`7f425e4`, Android 13): face is drawn, no app crash. Unfolded face not confirmed: the emulator died during the screenshot.
- GitHub secrets cannot be written from the cloud session (proxy refuses). Asked Patrick about keeping the trial key in the private Tolliver-Cleanup repo; no answer yet. Patrick has approved putting the trial APK on the public releases page.
- Emulators running the normal arm64 build crash in translated code, old and new versions alike; use the x86_64 test copy.

## Exact next step
1. Check both GitHub runs for the newest commit on this branch and fix anything red.
2. Settle signing (see above) and give Patrick the APK and install steps.

## Not verified without a real phone
Camera eye tracking, who-is-talking accuracy, microphone and voice, face recognition, speed and battery on the Fold 7, and real folding.

## Open questions
- None traced to code right now. The "pick up my son from school" loop is fixed (it was mistaken for teaching).
- Play Store only (not needed now): `com.example.*` IDs are rejected and target SDK 34 is too old.
