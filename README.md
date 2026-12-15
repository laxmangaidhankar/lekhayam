# DhanDrishti

An offline Android app that keeps a street vendor's sales book **hands-free**. The vendor puts the phone on a
stand facing the counter, taps **Start capturing** and speaks each sale in Marathi or Hindi:
*"टोमॅटो चाळीस, कांदा साठ"*. The app records the items and the total, reads the entry back aloud and can
make a **PDF receipt** with the vendor's signature to share on WhatsApp or print.

Everything runs on the phone. Capture works without internet. Nothing leaves the device.

> Built for the iQOO AI hackathon (FinTech & Commerce track). `DhanDrishti_SPEC.md` is the original
> spec. The scope was later reduced to simple record keeping (see [Scope](#scope)). `BUILD_LOG.md` has the history.

---

## What it does

| Area | What the vendor gets |
|---|---|
| **Registration** (first run) | Shop name, owner name, mobile, address, what they sell, owner photo, finger signature, 4-digit PIN. Stored only on the phone. |
| **Login** | Mobile + PIN every time the app opens. Locks for 30 s after 5 wrong PINs. |
| **Home** | "Good Morning, *name*.", this week's strip (✓ on days with entries), today's cash total and entry count, a **Start capturing** card, quick actions (add by hand, set up the camera, help). |
| **Live capture** | Its own page: live camera, microphone, what was heard. Every sale shows for 5 seconds with **Undo / Edit / OK** before it is saved. Saying "नाही" / "नहीं" cancels. Unclear sales go to **Check these**. |
| **Voice item lists** | *"टोमॅटो चाळीस, कांदा साठ"* → two item lines, total ₹100. Say the quantity after the item (*"बटाटे दोन किलो पन्नास"*); it opens as 2 kg in the edit form. |
| **Add by hand** | Items with quantity + unit (kg, g, pc, dozen, L, ml) and amount. Every field is checked before saving. |
| **Receipts** | 80 mm PDF: shop details, receipt no., date, items, quantities, amounts, total, payment, signature. **Share** or **Print**. |
| **Records** | Entries by day with daily cash totals. Receipt and **Cancel entry** on each one. |
| **Settings** | Profile, camera set-up, listening language (Marathi / Hindi), lock app. |

### Scope
In this phase the app is **cash only**. Udhaar (credit) capture is switched off
(`CaptureCoordinator.UDHAAR_ENABLED = false`). A spoken udhaar sentence is parked in *Check these*, not saved.
UPI notification capture, the hash-chained signed ledger, the trust score, the credit passport QR, the lender
web dashboard and Firebase were removed. The ledger is still **append-only**: a cancelled entry stays in the
book as a correction and is left out of totals.

---

## Quick start

### 1. Requirements
- Windows with **Android Studio** (bundled JDK at `C:\Program Files\Android\Android Studio\jbr`)
- An Android phone, **Android 10 (API 29) or newer**, with USB debugging on
- About 300 MB free on the phone for the speech models

### 2. Get the build dependency and models
```powershell
cd C:\path\to\VouchAI
powershell -ExecutionPolicy Bypass -File tools\fetch_models.ps1
```
This downloads the sherpa-onnx AAR into `android/app/libs/` and the models into `models/` (git-ignored). Every
file is checked against the SHA-256 in `tools/checksums.txt`, and a broken or partial download is fetched again.

| File on the phone (`…/files/models/`) | Size | Needed for |
|---|---|---|
| `asr/silero_vad.onnx` | 0.6 MB | detecting speech |
| `asr/mr/model.int8.onnx` + `tokens.txt` | 132 MB | Marathi speech |
| `asr/hi/model.int8.onnx` + `tokens.txt` | 132 MB | Hindi speech |
| `vision/*`, `llm/*` | — | optional (banknote detector, scale display, LLM); the app runs without them |

### 3. Build, test, install
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cd android
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
Or open `android/` in Android Studio and press **Run ▶**.

> **Xiaomi / Redmi / POCO:** `adb install` fails with `INSTALL_FAILED_USER_RESTRICTED` unless you tap
> **Install** on the phone within a few seconds. To skip the prompt, turn on **Developer options → Install via USB**.

### 4. Copy the speech models to the phone
```powershell
powershell -ExecutionPolicy Bypass -File tools\push_models.ps1
```
The script opens the app first so that **the app creates its own model folders**, then copies the files into
them.

> Don't create the folders with `adb shell mkdir`. On Android 11+ those folders belong to the *shell* user and the
> app cannot read inside them, so it says "Speech model not installed yet" although the files are there.

Uninstalling the app or clearing its storage deletes the models. Reinstalling with **Run ▶** or
`adb install -r` keeps them.

### 5. First use
1. Register: shop details → photo → signature → PIN.
2. **Settings → Listening language** → मराठी or हिंदी.
3. **Home → Set up the camera**: mark where the scale and the cash tray are.
4. **Home → Start capturing** and speak a sale.

Debug builds have a **Type what was said** box on the capture page. It sends typed text through the same parser
as speech, so you can test without a microphone or model.

---

## What to say

| Say | Result |
|---|---|
| एकशे वीस झाले · सौ बीस हो गए | Cash sale ₹120 |
| टोमॅटो चाळीस, कांदा साठ | 2 items, total ₹100 |
| बटाटे दोन किलो पन्नास | Potato, 2 kg, ₹50 |
| आंबा 1 डझन दोनशे पन्नास, केळी ₹60 | Mango 1 dozen ₹250, banana ₹60 |
| नाही · नहीं (within 5 s) | Cancel the last entry |
| हो · हाँ | "Yes" to a confirm question |

Say the item first, then the quantity, then the price. Numbers can be words (*एकशे वीस*, *डेढ़ सौ*) or digits. Item names come from a built-in list of ~30 vegetables and
fruits in English, Marathi and Hindi (`core/speech/Items.kt`), matched with small spelling tolerance.

---

## Architecture

```
 camera (CameraX) ──► scale OCR / cash-area motion / note detector ─┐
                                                                    ├─► SignalBus ─► FusionEngine ─► 5 s undo ─► Ledger (Room)
 mic (AudioRecord) ─► Silero VAD ─► IndicConformer ASR ─► SpeechParser ┘                                     │
                                                                                                            ├─► Records / Home totals
                                                                                                            └─► ReceiptPdf ─► share / print
```

| Module | Contents |
|---|---|
| `android/core` | Pure Kotlin, unit-tested, no Android. Money (`Long` paise), speech number/intent/item parsing, fusion rules, ledger view (totals, corrections), input validation, canonical JSON. |
| `android/app` | Android: Compose UI, CameraX capture service, sherpa-onnx speech, ML Kit OCR, MediaPipe detector, Room ledger, DataStore settings/profile, PDF receipts. |

Main app packages:

| Package | Role |
|---|---|
| `ui/auth` | Registration (4 steps), login, signature pad |
| `ui/home` | Home, Live capture page, entry sheet, help sheet, undo/confirm cards |
| `ui/ledger`, `ui/settings`, `ui/calibrate` | Records, Settings, camera set-up |
| `capture` | `CaptureService` (foreground camera + mic), `CaptureCoordinator` (undo window, confirm, commit) |
| `audio` | `AudioPipeline` (VAD → ASR → parser), `SherpaAsrEngine`, `TtsSpeaker` |
| `data` | `LedgerRepository` (append-only), `ProfileRepository` (PIN, photo, signature), settings |
| `receipt` | `ReceiptPdf` (android.graphics.pdf), share via FileProvider, print via PrintManager |
| `models` | `ModelManager`: finds and checks model files |

Every AI component sits behind an interface (`AsrEngine`, `LlmClient`, `ScaleReader`, `NoteDetector`,
`TextOcr`) with a no-op fallback, so the app runs without any model file.

### Design rules
- **Money is `Long` paise.** No floating point anywhere in amounts.
- **Offline.** Nothing on the capture path needs the network.
- **Append-only ledger.** The DAO has no update or delete. Corrections are new entries.
- **Private by default.** Audio and camera frames are processed in memory and dropped. The PIN is stored as
  PBKDF2-SHA256 with a random salt. Profile photo and signature live in app-private storage.

---

## Tests

```powershell
cd android
.\gradlew.bat :core:test --no-daemon
```
`core` has 57 test methods, several of them table-driven:
- speech parsing: 147 Marathi/Hindi utterances;
- fusion: 36 scenario files;
- item lists;
- validation: names, mobile, PIN, amounts, quantity + unit;
- money, ledger totals and corrections;
- notes/vision.

There are no app-module unit tests yet. UI and capture are checked on a real device.

**Performance (latency, battery, ASR speed on the iQOO 16) has not been measured yet.** Numbers will be added here
once they are measured on the target device.

---

## Troubleshooting

| Symptom | Fix |
|---|---|
| "Speech model not installed yet" | Run `tools\push_models.ps1` (it fixes folder ownership). Check that the listening language is Marathi or Hindi, not English. Stop and start capture after changing language. |
| `INSTALL_FAILED_USER_RESTRICTED` | Tap **Install** on the phone, or enable **Install via USB**, or use Android Studio **Run ▶**. |
| `adb` not recognised | `$env:Path += ";$env:LOCALAPPDATA\Android\Sdk\platform-tools"` |
| Camera preview black | Grant camera permission. Close other apps using the camera. |
| Old entries gone after update | The database changed to version 2 in the record-keeping rewrite. Older test data was cleared once. |

---

## Repository layout

| Path | What |
|---|---|
| `android/` | Gradle project: `core` + `app` (AGP 9.5.3, Kotlin 2.4.0, compileSdk 37, minSdk 29) |
| `tools/` | `fetch_models.ps1`, `push_models.ps1`, `checksums.txt` |
| `ml/` | Notes on the speech models and the banknote detector |
| `models/` | Downloaded model files (git-ignored) |
| `DhanDrishti_SPEC.md` | Original specification |
| `BUILD_LOG.md` | What was built in each phase |
| `THIRD_PARTY.md` | Every library and model, with licence and source |

## Licences
Third-party libraries and models are listed in `THIRD_PARTY.md`. The speech models are AI4Bharat IndicConformer
(MIT), via the sherpa-onnx compatible export at
[huggingface.co/udyogmandir/indicconformer-sherpa-onnx](https://huggingface.co/udyogmandir/indicconformer-sherpa-onnx).
