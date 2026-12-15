# DhanDrishti

**An offline-first, hands-free voice and vision sales ledger built for India's informal micro-merchants.**

[![Platform](https://img.shields.io/badge/Platform-Android%2010%2B%20(API%2029%2B)-3DDC84?style=flat-square&logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![On-Device AI](https://img.shields.io/badge/AI-100%25%20On--Device%20(Sherpa--ONNX%20%2B%20MediaPipe)-00E676?style=flat-square)](#system-architecture)
[![Offline](https://img.shields.io/badge/Network-Zero%20Internet%20Required-1A1D26?style=flat-square)](#engineering-principles)

> **Built for the iQOO AI Hackathon — FinTech & Commerce Track.**  
> DhanDrishti turns an ordinary smartphone propped on a counter stand into an autonomous, privacy-preserving point-of-sale and bookkeeping companion—requiring **zero typing, zero extra hardware, and zero cloud connectivity**.

---

## The Problem & Vision

Millions of street vendors, *thela* owners, and neighborhood retailers run high-velocity cash businesses where manual bookkeeping fails. Typing every sale into an app is impossible with wet hands or a crowded counter, while paper notebooks remain error-prone and difficult to audit.

**DhanDrishti** bridges that gap by fusing **regional speech recognition (Marathi & Hindi)** with **on-device computer vision** (scale OCR, cash-tray motion, and banknote detection). The vendor simply places their phone facing the counter, taps **Start Capturing**, and speaks sales naturally as they pack items—while the app parses quantities, calculates totals, reads confirmations aloud, and generates signed 80 mm thermal/PDF receipts.

---

## Core Capabilities

| Module | Experience & Functionality |
| :--- | :--- |
| **On-Device Onboarding** | 4-step offline registration capturing shop profile, owner photo, touch-drawn signature, and a 4-digit PIN (salted PBKDF2-SHA256). |
| **PIN & Session Security** | Local authentication on app launch with automatic 30-second lockout after 5 consecutive failed attempts. |
| **Daily Command Home** | Personalized greeting, 7-day activity streak strip, real-time daily cash total, entry count, and one-tap **Start Capturing** trigger. |
| **Hands-Free Live Capture** | Dedicated capture console displaying live camera feed, active mic telemetry, and real-time speech transcription. |
| **5-Second Voice Undo Window** | Every parsed sale pauses for 5 seconds with **Undo / Edit / OK** actions—or instant voice cancellation via *"नाही"* / *"नहीं"*. Ambiguous inputs route safely to **Check These**. |
| **Natural Item & Unit Parsing** | Multi-item vernacular utterances like *"टोमॅटो चाळीस, कांदा साठ"* or *"बटाटे दोन किलो पन्नास"* automatically resolve items, units (`kg`, `g`, `pc`, `dozen`, `L`, `ml`), and totals (`₹100`). |
| **Manual Quick-Entry** | Validated manual entry form supporting custom quantities, standard retail units, and instant price checks. |
| **Signed 80 mm PDF Receipts** | Generates print-ready thermal-style receipts with shop metadata, receipt number, itemized breakdown, and the vendor's signature—ready for WhatsApp sharing or direct printing. |
| **Append-Only Audit Ledger** | Day-wise sales records with daily cash totals. Cancelled entries remain preserved as non-destructive correction records excluded from totals. |

### Current Scope
This release focuses exclusively on **verified cash commerce**:
* **Cash-Only Mode:** Credit (*udhaar*) tracking is disabled (`CaptureCoordinator.UDHAAR_ENABLED = false`); spoken credit phrases are quarantined in *Check These* rather than committed.
* **Pure Local Architecture:** Cloud sync, UPI notification listeners, and external web dashboards are intentionally excluded so all financial and biometric data remains strictly on-device.
* **Immutable Accounting:** The Room database enforces an append-only ledger where cancellations are recorded as explicit reversal entries rather than destructive deletes.

---

## System Architecture

DhanDrishti separates pure domain logic (`:core`) from Android hardware pipelines (`:app`), allowing deterministic testing of speech parsers and fusion rules without device dependencies.

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│                         ON-DEVICE MULTIMODAL PIPELINE                        │
│                                                                              │
│  CameraX Frame Stream ──► Scale OCR / Cash-Tray Motion / Banknote Detector ──┼──┐
│                                                                              │  │
│  AudioRecord (16 kHz) ──► Silero VAD ──► IndicConformer ASR ──► SpeechParser ┼──┤
│                                                                              │  ▼
│                                                            ┌──────────────────────┐
│                                                            │     SignalBus        │
│                                                            └──────────┬───────────┘
│                                                                       ▼
│  Room Append-Only Ledger ◄── 5s Undo / Voice Confirm ◄───── FusionEngine          │
│         │                                                                    │
│         ├──► Home Dashboard & Daily Totals                                   │
│         └──► ReceiptPdf (80mm PDF Generator ──► WhatsApp Share / Print)      │
└──────────────────────────────────────────────────────────────────────────────┘
```

### Module Breakdown

* **`:core` (Pure Kotlin — Zero Android Dependencies):**
  * Exact integer arithmetic (`Long` paise) eliminating floating-point rounding bugs.
  * Vernacular number, unit, item, and intent parsers with fuzzy spelling tolerance (`core/speech/Items.kt`).
  * Multimodal `FusionEngine`, ledger balance/correction aggregators, and strict input validators.
* **`:app` (Android / Jetpack Compose):**
  * `capture/` — Foreground `CaptureService` (CameraX + AudioRecord) and `CaptureCoordinator` state machine.
  * `audio/` — `AudioPipeline` (Silero VAD → Sherpa-ONNX IndicConformer ASR → Parser) and `TtsSpeaker` voice readback.
  * `data/` — Append-only `LedgerRepository`, `ProfileRepository`, and DataStore preferences.
  * `receipt/` — Native `android.graphics.pdf` 80 mm receipt renderer with `FileProvider` sharing and `PrintManager` support.
  * `models/` — `ModelManager` with SHA-256 verification and graceful no-op fallbacks (`AsrEngine`, `ScaleReader`, `NoteDetector`, `TextOcr`, `LlmClient`).

### Engineering Principles
1. **Integer-First Currency:** Every monetary value is stored and computed in `Long` paise.
2. **Zero-Network Execution:** Full voice and vision capture operates in Airplane Mode.
3. **Ephemeral Media Processing:** Camera frames and raw audio buffers are processed in RAM and immediately discarded—never written to disk.
4. **Hardware-Isolated Credentials:** PINs use salted PBKDF2-SHA256; owner photos and signatures are stored exclusively in app-private internal storage.

---

## Getting Started

### Prerequisites
* **OS & IDE:** Windows with Android Studio (using bundled JDK 17/21 at `C:\Program Files\Android\Android Studio\jbr`)
* **Target Device:** Physical Android smartphone running **Android 10 (API 29) or higher** with USB Debugging enabled
* **Storage:** ~300 MB free internal storage for offline speech models

### 1. Fetch Dependencies & Speech Models
Run the setup script from the repository root to download the `sherpa-onnx` AAR and verify all model weights against `tools/checksums.txt`:

```powershell
cd C:\path\to\DhanDrishti
powershell -ExecutionPolicy Bypass -File tools\fetch_models.ps1
```

| Model Artifact (`…/files/models/`) | Size | Purpose |
| :--- | :--- | :--- |
| `asr/silero_vad.onnx` | 0.6 MB | Real-time Voice Activity Detection (VAD) |
| `asr/mr/model.int8.onnx` + `tokens.txt` | 132 MB | Offline Marathi speech recognition |
| `asr/hi/model.int8.onnx` + `tokens.txt` | 132 MB | Offline Hindi speech recognition |
| `vision/*`, `llm/*` | Optional | Banknote detection, digital scale OCR, and local LLM fallback |

### 2. Build, Test & Install
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cd android
.\gradlew.bat :core:test :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
```
*(Alternatively, open `android/` directly in Android Studio and click **Run ▶**.)*

> **Note for Xiaomi / Redmi / POCO Devices:** `adb install` may fail with `INSTALL_FAILED_USER_RESTRICTED` unless you tap **Install** on the device prompt or enable **Developer Options → Install via USB**.

### 3. Push Speech Models to the Device
```powershell
powershell -ExecutionPolicy Bypass -File tools\push_models.ps1
```
> **Important:** Always use `push_models.ps1` rather than `adb shell mkdir`. On Android 11+, directories created via `adb shell` are owned by the `shell` user, preventing the app from reading model files. The script launches the app first so it creates its own sandboxed directories with proper permissions.

### 4. First-Run Setup
1. Complete the **4-step registration** (shop info, owner photo, signature, 4-digit PIN).
2. Navigate to **Settings → Listening Language** and choose **मराठी** or **हिंदी**.
3. Open **Home → Set up the camera** to calibrate the weighing scale and cash-tray zones.
4. Tap **Start Capturing** and speak a transaction.

*Tip: Debug builds include a **Type what was said** simulation input on the capture screen, routing text directly through the speech parser for rapid testing without audio.*

---

## Voice Command Reference

Speak the **item name**, followed by **quantity/unit**, and **total amount** (supports both spoken number words and digits across ~30 common produce items in English, Marathi, and Hindi):

| Spoken Input (Marathi / Hindi) | Parsed Action |
| :--- | :--- |
| *"एकशे वीस झाले"* · *"सौ बीस हो गए"* | Logs a general cash sale of **₹120** |
| *"टोमॅटो चाळीस, कांदा साठ"* | Logs **2 line items** (Tomato ₹40, Onion ₹60) — Total **₹100** |
| *"बटाटे दोन किलो पन्नास"* | Logs **Potato — 2 kg — ₹50** |
| *"आंबा 1 डझन दोनशे पन्नास, केळी ₹60"* | Logs **Mango (1 dozen, ₹250)** + **Banana (₹60)** |
| *"नाही"* · *"नहीं"* *(within 5 seconds)* | Cancels the pending entry before commit |
| *"हो"* · *"हाँ"* | Confirms a pending prompt |

---

## Testing & Verification

Run the pure-Kotlin test suite covering **57 unit test methods** across speech parsing (147 utterances), multimodal fusion (36 scenario fixtures), ledger immutability, and input validation:

```powershell
cd android
.\gradlew.bat :core:test --no-daemon
```

*Note: On-device latency, thermal profile, and battery benchmarks for the target iQOO device will be appended following hardware profiling.*

---

## Troubleshooting

| Issue | Resolution |
| :--- | :--- |
| **"Speech model not installed yet"** | Run `tools\push_models.ps1` to ensure proper app-sandbox ownership. Confirm the listening language is set to Marathi or Hindi, then restart capture. |
| **`INSTALL_FAILED_USER_RESTRICTED`** | Accept the on-screen install prompt on the phone, enable **Install via USB** in Developer Options, or deploy via Android Studio **Run ▶**. |
| **`adb` command not found** | Add platform-tools to your session path: `$env:Path += ";$env:LOCALAPPDATA\Android\Sdk\platform-tools"` |
| **Black camera preview** | Verify camera permissions are granted and close any background apps holding camera locks. |
| **Previous test entries missing** | Schema v2 introduced the append-only record-keeping model and cleared v1 prototype data during migration. |

---

## Repository Structure

```text
DhanDrishti/
├── android/               # Multi-module Gradle project (AGP 9.5.3, Kotlin 2.4.0, SDK 37, minSdk 29)
│   ├── core/              # Pure Kotlin domain logic, parsers, fusion engine & unit tests
│   └── app/               # Jetpack Compose UI, CameraX, Sherpa-ONNX, Room DB & PDF engine
├── tools/                 # PowerShell scripts (fetch_models.ps1, push_models.ps1) & SHA-256 checksums
├── ml/                    # Documentation for IndicConformer ASR & banknote detection models
├── models/                # Local model weights (git-ignored)
├── DhanDrishti_SPEC.md    # Original architectural specification
├── BUILD_LOG.md           # Phase-by-phase engineering log
└── THIRD_PARTY.md         # Open-source dependencies & model attributions
```

---

## Attributions & Licenses

* **Speech Recognition:** [AI4Bharat IndicConformer](https://huggingface.co/udyogmandir/indicconformer-sherpa-onnx) (MIT License), exported for [Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx).
* **Full Dependency List:** See [`THIRD_PARTY.md`](./THIRD_PARTY.md) for complete library and model licensing details.
