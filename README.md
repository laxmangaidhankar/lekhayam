<div align="center">


<img src="docs/images/banner.svg" alt="Lekhayam" width="720"/>

### Every Sale Counts.

**An offline-first, hands-free voice and vision sales ledger built for India's informal micro-merchants.**

Put the phone on a stand, tap **Start capturing**, and say *"टोमॅटो चाळीस, कांदा साठ"*.
Lekhayam records every item and the total, reads it back, and makes a **PDF receipt with your signature**,
ready to share on WhatsApp or print.

No typing · No extra hardware · No internet · Marathi & Hindi

[![Platform](https://img.shields.io/badge/Platform-Android%2010%2B%20(API%2029%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![On-device AI](https://img.shields.io/badge/AI-100%25%20on--device-00A86B?style=flat-square)](#-architecture)
[![Offline](https://img.shields.io/badge/Network-not%20required-1A1D26?style=flat-square)](#-data--privacy)
[![Speech](https://img.shields.io/badge/Speech-%E0%A4%AE%E0%A4%B0%E0%A4%BE%E0%A4%A0%E0%A5%80%20%C2%B7%20%E0%A4%B9%E0%A4%BF%E0%A4%82%E0%A4%A6%E0%A5%80-FF7A00?style=flat-square)](#-what-to-say)
[![Core tests](https://img.shields.io/badge/core%20tests-57%20passing-2EA44F?style=flat-square)](#-tests)

**[Why](#-why-lekhayam)** · **[Live proof](#-live-proof-voice--items--ledger)** · **[Screens](#-screens)** ·
**[Features](#-features)** · **[What to say](#-what-to-say)** · **[Architecture](#-architecture)** ·
**[Privacy](#-data--privacy)** · **[Quick start](#-quick-start)** · **[Tests](#-tests)** · **[Troubleshooting](#-troubleshooting)**

<br/>

<img src="docs/images/home.png" alt="Lekhayam home screen" width="280"/>
&nbsp;&nbsp;&nbsp;
<img src="docs/images/speaking.png" alt="Speaking a sale into Lekhayam" width="280"/>

<sub>Built for the <b>iQOO AI Hackathon</b>: FinTech & Commerce track</sub>

</div>

---

## 💡 Why Lekhayam

Millions of street vendors, *thela* owners and neighbourhood shops run fast cash businesses where
bookkeeping breaks down. Typing every sale into an app is impossible with wet hands and a crowded counter. Paper
notebooks are filled in from memory at night, if at all, so the day's real sales are guesswork.

Lekhayam turns an ordinary phone propped on the counter into a **listener that keeps the book**:

- 🗣 **Hands-free:** say the sale the way you'd tell a helper. Items, quantities and prices are picked out of one
  sentence, and the total is added up for you.
- ✅ **Checked before saving:** every entry is read aloud and held for 5 seconds with **Undo**. Unclear ones are
  asked again (*"बरोबर?"*) or parked in **Check these**. Nothing is silently guessed.
- 🧾 **Proof for the customer:** one tap makes a receipt PDF with the shop's details, each item, the total and the
  owner's signature.
- 📴 **Fully on-device:** speech recognition, parsing, storage and PDFs all run on the phone, in airplane mode.

### How it compares

| | **Lekhayam** | Paper notebook | Typing-based ledger apps | Billing / POS machine |
|---|---|---|---|---|
| **Recording a sale** | Speak one sentence, hands stay free | Write by hand | Type amount and items | Key in or scan items |
| **Item lines + total** | From speech; total = sum of items | Manual | Manual | Yes, needs an item catalogue |
| **Works offline** | ✅ fully, including speech | ✅ | Often needs sign-in or sync | Usually |
| **Marathi / Hindi voice** | ✅ on-device | — | Mostly text input | — |
| **Mistake handling** | Readback · 5 s undo · confirm question · *Check these* | Cross out | Edit later | Void slip |
| **Customer receipt** | PDF with signature, share or print | Handwritten slip | Varies | Printed slip |
| **Extra hardware** | Phone + stand | — | — | Printer / terminal |

---

## 🔍 Live proof: voice → items → ledger

This is **real output** from the `core` module, captured from the code for this README. Nothing below is made up.

**① The vendor says**

```text
टोमॅटो एक किलो चाळीस बटाटे दोन किलो पन्नास रुपये
```

**② Speech → item lines** · `core/speech/SpeechParser.kt` + `core/speech/Items.kt`

```json
[
  { "itemCode": "TOMATO", "name": "टोमॅटो", "qty": "एक किलो",  "amountPaise": 4000 },
  { "itemCode": "POTATO", "name": "बटाटा",  "qty": "दोन किलो", "amountPaise": 5000 }
]
```

**③ Fusion → draft entry** · `core/fusion/FusionEngine.kt`

```text
type = SALE   mode = CASH   amountPaise = 9000   (₹90 = ₹40 + ₹50)   confidence = 73.00 %
```

**④ Commit policy** · `CommitPolicy` + `CaptureCoordinator`

| Confidence | What the app does |
|---|---|
| **≥ 75 %** | Reads the entry aloud and shows it for **5 s** with Undo / Edit / OK, then saves it |
| **50 – 75 %** | Asks **"बरोबर?"** and listens for *हो / नाही* (if the optional on-device LLM is installed, it tries that first) |
| **< 50 %** | Not saved. Goes to **Check these**, where the vendor fixes or dismisses it |

Speech alone gives this sentence **73 %**, so the app asks to confirm. Camera evidence (scale reading, notes in
the cash tray) can raise the confidence of a sale.

**⑤ Saved** to the on-phone ledger (Room, append-only). It appears in today's totals and **Records**, and
makes a receipt PDF on request. All money is a whole number of **paise** (`Long`), never a float.

---

## 📱 Screens

<table>
<tr>
<td align="center" width="33%"><img src="docs/images/registartion.png" width="230"/><br/><b>Registration</b><br/><sub>Shop details · photo · signature · PIN</sub></td>
<td align="center" width="33%"><img src="docs/images/login.png" width="230"/><br/><b>Login</b><br/><sub>Mobile + 4-box PIN, offline</sub></td>
<td align="center" width="33%"><img src="docs/images/home.png" width="230"/><br/><b>Home</b><br/><sub>Greeting · week strip · today · Start capturing</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/capture.png" width="230"/><br/><b>Live capture</b><br/><sub>Camera + mic · what was heard</sub></td>
<td align="center"><img src="docs/images/undo.png" width="230"/><br/><b>5-second undo</b><br/><sub>Items · total · Undo / Edit / OK</sub></td>
<td align="center"><img src="docs/images/entry.png" width="230"/><br/><b>Add by hand</b><br/><sub>Item · qty + unit · amount, validated</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/receipt.png" width="230"/><br/><b>PDF receipt</b><br/><sub>Items · total · signature · share / print</sub></td>
<td align="center"><img src="docs/images/settings.png" width="230"/><br/><b>Settings</b><br/><sub>Profile · camera · language · lock</sub></td>
</tr>
</table>

> 📸 Screenshots live in [`docs/images/`](docs/images/README.md). That page lists every file name and the `adb`
> commands to capture them.

---

--- 
### System Architecture

<img width="686" height="965" alt="image" src="https://github.com/user-attachments/assets/2d4b2140-12be-4dd8-9ec8-78e35c7f5bae" />


## ✨ Features

| Module | What the vendor gets |
| :--- | :--- |
| **Registration** | 4 offline steps: shop name, owner, mobile, address, business type → owner photo → finger signature → 4-digit PIN |
| **Login** | Mobile + PIN on every launch. Logs in on the 4th digit; 30-second lockout after 5 wrong tries |
| **Home** | *"Good Morning, name."*, Mon–Sun activity strip, today's cash and entry count, one-tap **Start capturing**, quick actions |
| **Live capture** | Its own page: live camera, microphone, the words heard. Keeps running in the background if you go back |
| **5-second undo** | Every sale waits 5 s with **Undo / Edit / OK**. Saying *"नाही" / "नहीं"* cancels. Unclear sales go to **Check these** |
| **Item & unit parsing** | *"टोमॅटो चाळीस, कांदा साठ"* → 2 lines, ₹100. *"बटाटे दोन किलो पन्नास"* → Potato, 2 kg, ₹50 |
| **Add by hand** | Item · quantity + unit (kg, g, pc, dozen, L, ml) · amount, each field validated |
| **PDF receipts** | 80 mm receipt: shop details, number, date, items, qty, amounts, total, payment, **signature**. Share or print |
| **Records** | Day-wise entries with daily cash totals. **Receipt** and **Cancel entry** on each one |
| **Settings** | Profile with photo and signature, camera set-up, listening language (मराठी / हिंदी), lock app |

<details>
<summary><b>Feature details</b></summary>

#### Registration & login
- The PIN is stored as **PBKDF2-SHA256** (60,000 iterations, random 16-byte salt), never as plain text.
- The owner photo and signature are files in app-private storage. The signature is drawn on a pad and cropped to the ink.
- Errors show under each field as you type (see [Input rules](#input-rules)).

#### Live capture
- A foreground service runs **CameraX** and **AudioRecord (16 kHz mono)**.
- **Speech:** Silero VAD cuts speech segments → IndicConformer (sherpa-onnx) transcribes → `SpeechParser` finds
  numbers, items, quantities, yes/no.
- **Camera (optional models):** reads a digital scale display, notices hand movement in the cash area, detects
  banknotes. These add evidence to a sale. Without the vision models the app runs on speech alone.
- **Readback** in the vendor's language. The app never transcribes its own voice.

#### Receipts
- Rendered with `android.graphics.pdf` at 80 mm width.
- Shared through `FileProvider` to WhatsApp, email or Drive. Printed through Android's `PrintManager`.

#### Records
- The ledger is **append-only**: the DAO has no update or delete. **Cancel entry** writes a correction, the original
  stays in the book, and totals leave it out.

</details>

### Scope of this release
- **Cash only.** Credit (*udhaar*) capture is switched off (`CaptureCoordinator.UDHAAR_ENABLED = false`). Spoken
  credit sentences are parked in *Check these*, not saved.
- **Purely local.** Cloud sync, UPI notification capture and the earlier lender web dashboard were removed, so all
  data stays on the phone.

---

## 🗣 What to say

**Order:** item → quantity → price. Numbers can be words (*एकशे वीस*, *डेढ़ सौ*, *दीड*) or digits.

| Say | Recorded as |
| :--- | :--- |
| *एकशे वीस झाले* · *सौ बीस हो गए* | Cash sale **₹120** |
| *टोमॅटो चाळीस, कांदा साठ* | Tomato ₹40 + Onion ₹60 = **₹100** |
| *टोमॅटो एक किलो चाळीस बटाटे दोन किलो पन्नास रुपये* | Tomato 1 kg ₹40 + Potato 2 kg ₹50 = **₹90** |
| *प्याज दो किलो साठ रुपये, धनिया दस, नींबू बीस हो गया* | Onion 2 kg ₹60 + Coriander ₹10 + Lemon ₹20 = **₹90** |
| *आंबा 1 डझन दोनशे पन्नास, केळी ₹60* | Mango 1 dozen ₹250 + Banana ₹60 = **₹310** |
| *नाही* · *नहीं* (within 5 s) | Cancel the pending entry |
| *हो* · *हाँ* | Yes, to *"बरोबर?"* |

The item list covers **29 common vegetables and fruits** in English, Marathi and Hindi, with small spelling
tolerance. Every example above is a unit test.

---

## 🏗 Architecture

```mermaid
flowchart LR
    subgraph Phone["Android phone · offline"]
        MIC["🎙 Microphone<br/>16 kHz"] --> VAD["Silero VAD"] --> ASR["IndicConformer<br/>mr / hi · sherpa-onnx"] --> SP["SpeechParser<br/>numbers · items · yes/no"]
        CAM["📷 CameraX"] --> VIS["Scale OCR · cash-area motion<br/>note detector (optional)"]
        SP --> BUS(("SignalBus"))
        VIS --> BUS
        BUS --> FUS["FusionEngine<br/>draft + confidence"]
        FUS --> POL{"CommitPolicy"}
        POL -- "≥ 75 %" --> UNDO["Readback<br/>+ 5 s Undo"]
        POL -- "50–75 %" --> ASK["बरोबर?<br/>हो / नाही"]
        POL -- "< 50 %" --> CHK["Check these"]
        UNDO --> DB[("Room ledger<br/>append-only")]
        ASK --> DB
        DB --> UI["Home · Records"]
        DB --> PDF["ReceiptPdf"] --> OUT["Share / Print"]
    end
```

Lekhayam separates pure domain logic (`:core`) from Android hardware pipelines (`:app`), so speech parsing and
fusion rules are tested without a device.

| Module | Contents |
| :--- | :--- |
| **`:core`**, pure Kotlin, no Android | `Long`-paise money · number words · speech intent, item and unit parsing · `FusionEngine` + `CommitPolicy` · ledger view (totals, corrections) · input validation · canonical JSON |
| **`:app`**, Android | Compose UI · `CaptureService` (CameraX + AudioRecord) · sherpa-onnx speech · ML Kit OCR · MediaPipe detector · optional LiteRT-LM · Room · DataStore · PDF receipts · Hilt |

| Package (`:app`) | Role |
| :--- | :--- |
| `ui/auth` | Registration (4 steps), login, signature pad |
| `ui/home` | Home, Live capture page, entry sheet, help sheet, undo / confirm cards |
| `ui/ledger` · `ui/settings` · `ui/calibrate` | Records, Settings, camera set-up |
| `capture` | `CaptureService`, `CaptureCoordinator` (undo window, confirm, commit) |
| `audio` | `AudioPipeline` (VAD → ASR → parser), `SherpaAsrEngine`, `TtsSpeaker` |
| `data` | `LedgerRepository` (append-only), `ProfileRepository` (PIN, photo, signature), `SettingsRepository` |
| `receipt` | `ReceiptPdf`, `ReceiptService`, share / print |
| `models` | `ModelManager`: locates model files, creates their folders, verifies SHA-256 |

**Swappable AI.** Every model sits behind an interface (`AsrEngine`, `LlmClient`, `ScaleReader`, `NoteDetector`,
`TextOcr`) with a no-op fallback, so the app installs and runs with no model files at all.

### Engineering principles
1. **Integer money:** every amount is stored and computed as `Long` paise.
2. **Zero network:** voice and vision capture work in airplane mode.
3. **Ephemeral media:** camera frames and audio are processed in memory and dropped, never written to disk.
4. **Append-only book:** corrections are new entries; nothing is overwritten or deleted.
5. **Honest AI:** the app never invents a sale. Uncertain results are confirmed or parked, not saved.

### Tech stack

| Layer | Library | Version |
| :--- | :--- | :--- |
| Build | Android Gradle Plugin · Kotlin · KSP | 9.5.3 · 2.4.0 · 2.3.15 |
| UI | Jetpack Compose BOM · Material 3 · Navigation | 2026.12.00 · BOM · 2.10.2 |
| DI | Hilt | 2.61 |
| Storage | Room · DataStore | 2.8.5 · 1.3.0 |
| Camera | CameraX | 1.7.0 |
| Speech | sherpa-onnx AAR + AI4Bharat IndicConformer | 2.0.4 |
| Vision | ML Kit Text Recognition · MediaPipe Tasks Vision | 16.0.1 · 1.4.0 |
| LLM (optional) | LiteRT-LM | 0.20.1 |

---

---

### Database Schema 

<img width="801" height="796" alt="image" src="https://github.com/user-attachments/assets/2833c168-c7c8-4a4a-8f37-ec6385c457b7" />

---
## 🔒 Data & privacy

| Data | Where it lives | Leaves the phone? |
| :--- | :--- | :--- |
| Sales entries, items, totals | Room database, app-private | Only inside a receipt you choose to share |
| Shop details, mobile | DataStore, app-private | Printed on receipts you share |
| PIN | PBKDF2-SHA256 hash + salt, app-private | Never |
| Owner photo, signature | `files/profile/`, app-private | The signature is printed on receipts |
| Audio | In memory while recognising, then dropped | Never |
| Camera frames | In memory while analysing, then dropped | Never |
| Receipt PDFs | App cache, shared via FileProvider | Only when you tap **Share** |

There is **no server, no analytics and no online account**.

### Input rules

| Field | Rule |
| :--- | :--- |
| Shop / owner name | 2–40 characters; letters in any script (Devanagari included), digits, space and `. & ' -` |
| Mobile | 10 digits, starting with 6, 7, 8 or 9 |
| PIN | 4 digits, not all the same (1111) and not a straight run (1234, 9876) |
| Amount | ₹1 – ₹50,000, at most 2 decimals |
| Quantity | > 0, at most 3 decimals, within a per-unit maximum (500 kg · 50,000 g · 100 dozen …) |

All rules live in `core/util/Validate.kt` and are unit-tested.

---

## 🚀 Quick start

**You need:** Windows + Android Studio (bundled JDK) · Android 10+ phone with USB debugging · ~300 MB free on the phone.

```powershell
# 1 · Download the sherpa-onnx AAR + speech models (each file is checked against tools/checksums.txt)
powershell -ExecutionPolicy Bypass -File tools\fetch_models.ps1

# 2 · Build, test, install
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cd android
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk      # or open android/ in Android Studio → Run ▶
cd ..

# 3 · Copy the models to the phone (opens the app first so it owns its model folders)
powershell -ExecutionPolicy Bypass -File tools\push_models.ps1
```

**On the phone:**
1. Register.
2. **Settings → Listening language → मराठी / हिंदी**.
3. **Home → Set up the camera**.
4. **Start capturing** and speak.

> 💡 Debug builds show a **Type what was said** box on the capture page. It sends typed text through the same
> parser as speech, so you can test without a microphone or model.

> 📱 **Xiaomi / Redmi / POCO:** `adb install` fails with `INSTALL_FAILED_USER_RESTRICTED` unless you tap
> **Install** on the phone, or enable **Developer options → Install via USB**.

### Models

| On the phone (`Android/data/com.dhandrishti.app/files/models/`) | Size | For | Licence |
| :--- | :--- | :--- | :--- |
| `asr/silero_vad.onnx` | 0.6 MB | Speech detection | MIT |
| `asr/mr/model.int8.onnx` + `tokens.txt` | 132 MB | Marathi speech | MIT (AI4Bharat) |
| `asr/hi/model.int8.onnx` + `tokens.txt` | 132 MB | Hindi speech | MIT (AI4Bharat) |
| `vision/*` · `llm/*` | — | Optional: banknotes, 7-segment scale, LLM resolver | see `THIRD_PARTY.md` |

> ⚠️ **Don't create model folders with `adb shell mkdir`.** On Android 11+ they belong to the *shell* user and the
> app cannot read inside them. It then reports *"Speech model not installed yet"* although the files are there.
> `push_models.ps1` handles this. Uninstalling the app deletes the models; reinstalling with `-r` or Run ▶ keeps them.

---

## 🧪 Tests

```powershell
cd android
.\gradlew.bat :core:test --no-daemon
```

| Suite | Covers |
| :--- | :--- |
| `SpeechParserTest` | 147 Marathi / Hindi utterances: number words, intents, yes / no |
| `ItemParserTest` | Item lists, quantities, total = sum, Hindi, digits and ₹ |
| `FusionScenarioTest` | 36 JSON scenarios: speech + scale + notes + motion → expected entry |
| `ValidateTest` | Names, mobile, PIN, amounts, quantity + unit, spoken quantities |
| `LedgerViewTest` · `MoneyTest` | Daily totals, corrections, paise formatting and parsing |
| `VisionTest` · `NotesTest` · `ResolverProtocolTest` · `CanonicalJsonTest` | Scale / notes logic, LLM output validation, JSON |

**57 test methods, all passing.** Several are table-driven over the case files above. UI and capture are checked
on a real device; the `:app` module has no unit tests yet.

### Performance
**Not measured yet.** These are the specification's *targets* for the iQOO 16, not results:

| Metric | Target |
| :--- | :--- |
| ASR real-time factor | ≤ 0.5 |
| Battery while capturing | ≤ 6 % per hour |

Measured numbers will replace this table after on-device profiling.

---

## 🛠 Troubleshooting

| Symptom | Fix |
| :--- | :--- |
| *"Speech model not installed yet"* | Run `tools\push_models.ps1`. Check **Settings → Listening language** is मराठी or हिंदी, then stop and start capture. |
| `INSTALL_FAILED_USER_RESTRICTED` | Tap **Install** on the phone, enable **Install via USB**, or use Android Studio **Run ▶**. |
| `adb` not recognised | `$env:Path += ";$env:LOCALAPPDATA\Android\Sdk\platform-tools"` |
| Nothing is heard | Speak near the phone after the spoken readback has finished. Check the microphone permission. |
| Black camera preview | Grant camera permission. Close other apps using the camera. |
| Old test entries missing | The database moved to version 2 in the record-keeping rewrite. Older prototype data was cleared once. |

---

## 🗺 Roadmap

- [ ] Udhaar (credit) per customer: balances and repayment receipts
- [ ] Marathi and Hindi UI text (speech already supports both; the UI is English today)
- [ ] Measured latency, battery and accuracy on the iQOO 16
- [ ] Day-end summary, spoken aloud and as a PDF
- [ ] Optional UPI payment capture

---

## 📁 Repository structure

```text
VouchAI/
├── android/                 Gradle project (AGP 9.5.3 · Kotlin 2.4.0 · compileSdk 37 · minSdk 29)
│   ├── core/                pure Kotlin domain logic, parsers, fusion engine + unit tests
│   └── app/                 Compose UI, CameraX, sherpa-onnx, Room, PDF receipts
├── tools/                   fetch_models.ps1 · push_models.ps1 · checksums.txt
├── ml/                      notes on the IndicConformer models and the banknote detector
├── docs/images/             README screenshots (see docs/images/README.md)
├── models/                  downloaded model files (git-ignored)
├── DhanDrishti_SPEC.md      original specification
├── BUILD_LOG.md             phase-by-phase engineering log
└── THIRD_PARTY.md           every library and model, with licence and source
```

## 📜 Attributions & licences

- **Speech recognition:** [AI4Bharat IndicConformer](https://huggingface.co/udyogmandir/indicconformer-sherpa-onnx)
  (MIT), exported for [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0).
- **Voice activity detection:** Silero VAD (MIT).
- **Everything else:** see [`THIRD_PARTY.md`](THIRD_PARTY.md) for every library and model with its licence.

<div align="center">
<br/>
<img src="docs/images/banner.svg" alt="Lekhayam" width="260"/>
<br/>
<sub>Made for the vendors who keep India's streets running.</sub>
</div>
