# DhanDrishti

An offline Android app that records a street vendor's sales hands-free (camera + mic + UPI notifications).
It stores them in a **tamper-evident**, hash-chained, hardware-key-signed ledger and issues a signed
"credit passport" QR. A lender's web dashboard verifies that QR in the browser.

See `DhanDrishti_SPEC.md` (the source of truth) and `BUILD_LOG.md` (progress).

## Layout
| Path | What |
|---|---|
| `android/` | Gradle project: `core` (pure Kotlin, all deterministic logic) and `app` (Android) |
| `web/` | Lender dashboard (React + TS + Vite + Tailwind), deployed to Firebase Hosting |
| `shared/test-vectors/` | Golden vectors that the Kotlin and TypeScript sides must both pass |
| `firebase.json`, `firestore.rules` | Hosting + Firestore (Spark plan, no Cloud Functions) |
| `demo/` | Demo scenarios and the stage script |
| `tools/` | Model fetch and push scripts |

## Build and test (Windows PowerShell)
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cd android
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
cd ..\web
npm install; npm run typecheck; npm test -- --run; npm run build
```
Run Vitest from a path with an upper-case drive letter (`C:\…`). A lower-case `c:` working directory makes Vitest fail on Windows.
