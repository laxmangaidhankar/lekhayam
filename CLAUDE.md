# CLAUDE.md — DhanDrishti

You are building **DhanDrishti** (working name), an offline Android app that records a street vendor's sales hands-free (camera + mic + UPI notifications), stores them in a hash-chained, hardware-key-signed ledger, and issues a signed "credit passport" QR that a lender's web dashboard verifies.

**Read `DhanDrishti_SPEC.md` fully before writing code. It is the source of truth.**

## Starting state
- The repo root contains this file and the spec. Git is initialised at the root.
- `android/` was created by the **Android Studio Empty Activity (Compose) wizard**: module `app`, package `com.dhandrishti.app`, min SDK 29, Kotlin DSL + version catalog. **Do not recreate or re-scaffold it.** Keep its AGP/Kotlin/Gradle wrapper versions unless an upgrade is required, and say so if you upgrade.
- If `android/` does not exist yet, stop and ask the user to create it with the wizard (spec §2.1).

## Goal: build end to end
Implement **all 14 phases of spec §19 in order**, from skeleton to polish. Do not stop after one phase unless something blocks you. For each phase:
1. Implement the deliverable.
2. Run the commands below. Fix failures before moving on.
3. Commit: `phase N: <short summary>`.
4. Append a short entry to `BUILD_LOG.md`: what was built, test results, anything stubbed, anything that needs the team (model file, real-device check, Firebase console step).

Pause and ask the user only when a step needs them: a model file to download, a real-device test (camera, mic, scale, notes), the Firebase project/console setup, or a decision listed in spec §21. While waiting, continue with the next phase work that does not depend on it.

## Architecture rules
- All deterministic logic (canonical JSON, hash chain, DER↔P1363, fusion rules, number/intent parsing, plausibility, passport, QR codec) goes in the pure-Kotlin `core` module with unit tests. Android code goes in `app`.
- Wrap every third-party AI/vision/speech API behind the spec's interfaces (`LlmClient`, `AsrEngine`, `ScaleReader`, `NoteDetector`, `TextOcr`), each with a fake or no-op implementation so the app runs without model files.
- Backend = **Firebase Spark plan only**: Hosting + Firestore (asia-south1) + Auth + App Check. **No Cloud Functions.** Attestation chains are verified in the lender's browser (spec §13).

## Hard rules
- **Money is `Long` paise. No floats** in money, ledger payloads or passports.
- **Never change a signed/hashed format** (spec §6, §11) without updating the Kotlin and TypeScript implementations **and** `shared/test-vectors/`. Both sides must pass the same vectors.
- The ledger is **append-only**: the DAO has no update/delete. Corrections are new `CORRECTION` entries. Only the debug tamper simulator may write raw SQL.
- Raw speech text, customer names, banknote serial numbers, images and audio must **never** go into signed payloads, passports, logs or Firestore.
- Nothing on the capture path may need the network. It must work in airplane mode.
- UI and docs use honest wording: "tamper-evident", "trust score / consistency score", "signed summary". Never "tamper-proof", "unforgeable" or "zero-knowledge".
- **No fake AI results in normal mode.** `FakeNoteDetector` and `DemoInjector` run only when Demo mode is on, and the UI labels them.
- The user-visible name lives only in `strings.xml` `app_name` (all locales), `web/index.html` `<title>` and the web `BRAND_NAME` constant (spec §2.2).

## Dependencies and APIs
- Check the official docs for current stable versions and API names before adding a dependency (LiteRT-LM Kotlin, MediaPipe Tasks Vision, ML Kit, sherpa-onnx, CameraX, Firebase). Put versions in `android/gradle/libs.versions.toml`.
- sherpa-onnx: download the Android AAR from its GitHub releases into `android/app/libs/` and record the version.
- **Do not use Ultralytics YOLO** (AGPL). Use MediaPipe Model Maker and the MediaPipe ObjectDetector.
- List every library, model, dataset and the attestation root certificates, with licence and source, in `THIRD_PARTY.md`.
- If a model file is missing, keep the no-op implementation, tell the user which file to fetch (spec §3.4) and write `tools/fetch_models.ps1` / `tools/push_models.ps1` for it.

## Commands (Windows PowerShell)
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cd android
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
cd ..\web
npm install; npm run typecheck; npm test -- --run; npm run build
# Phase 3+: firebase deploy --only hosting,firestore   (from repo root, after `firebase login` and `firebase use <project>`)
```
Model files go to `/sdcard/Android/data/com.dhandrishti.app/files/models/` via `tools/push_models.ps1`.

## Definition of done (whole project)
- A fresh install goes through onboarding, then live capture records cash, UPI and udhaar sales hands-free in airplane mode, with spoken readback.
- Integrity screen: Verify chain ✅; the tamper simulator shows the broken entry.
- A replayed banknote is flagged and lowers the trust score.
- Passport QR scanned by the hosted dashboard shows Signature valid ✅, metrics, flags and the device-attestation badge.
- The Perf HUD shows live latency, LLM backend and thermal state. Demo mode runs the stage script in `demo/DEMO_SCRIPT.md`.
- All tests pass and `README.md` documents setup, architecture and measured performance numbers.

## When unsure
Ask the user when a choice affects the signed formats, the demo script or the competition rules. Otherwise pick the simplest option consistent with the spec, note it in `BUILD_LOG.md`, and continue.

## Scope change (2026-12-15)
The team cut the scope to **simple record keeping**: PIN login + registration (photo, signature), live camera/voice capture of cash and udhaar, and PDF receipts from spoken item lists. The passport, integrity/signing, trust score, UPI and the web/Firebase parts were deleted. Rules above that refer to them (signed formats, test vectors, passport, Firebase) no longer apply; the money, offline and honest-wording rules still do.
