# DhanDrishti — Technical Design Specification (v1.1)

> **v1.1 changes:** Firebase on the free **Spark** plan with **no Cloud Functions** — device attestation is verified in the lender's browser. The Android project is created by the Android Studio wizard first (§2.1). "DhanDrishti" is the working name; the display name may change (§2.2).

> **Thesis:** Turn every street cart's phone into a hands-free, offline, tamper-evident record of sales — a "loan passport" for India's cash-first micro-merchants.
>
> **Target event:** iQOO AI hackathon, FinTech & Commerce track. Grand Finale on the **iQOO 16** (Snapdragon 8 Elite Extreme Gen 6, Android 17 / OriginOS 7).
>
> **Audience of this document:** Claude Code (the implementer) and the team. It is the single source of truth. If code and this spec disagree, update one of them deliberately — never silently.

---

## 0. Ground rules for the build

1. **Honest claims only.** The system is **tamper-evident** (edits after capture are detectable) and produces a **plausibility / trust score** (staged or fake sales are made hard, detectable and inconsistent). It is **not** "tamper-proof" or "unforgeable", and the passport is a **privacy-preserving signed summary**, not a zero-knowledge proof. All UI copy, README and pitch text must use this wording.
2. **Offline first.** Every P0 feature must work in airplane mode. Network is only used for optional sync and attestation-chain verification.
3. **Money is integers.** All amounts are `Long` **paise**. No floating point anywhere in money, ledger or signed payloads.
4. **Deterministic core, AI at the edges.** Hashing, signing, ledger, fusion rules and plausibility rules are plain deterministic Kotlin (unit-tested). The LLM is a fallback resolver and explainer, never the final judge.
5. **Every uncertain third-party API sits behind an interface** (`LlmClient`, `AsrEngine`, `ScaleReader`, `NoteDetector`, `TextOcr`) so it can be swapped or mocked.
6. **Competition rules:** work must be original and built during the Cup; public AI tools/models and standard Android tooling are allowed. Commit early and often (clear history), list every third-party model/library and its licence in `THIRD_PARTY.md`.
7. **Verify versions.** Dependency versions and some API names below may have moved. Before adding a dependency, check the official docs for the current stable coordinates and API; record the version used.

### Priority tags
- **P0** = needed for the live demo. **P1** = strongly wanted. **P2** = stretch.

---

## 1. Product scope (MVP)

### 1.1 Primary user
A **fruit & vegetable cart vendor** (single vendor category for MVP). Sells ₹2,000–₹3,000/day, mostly cash, some UPI, some credit (udhaar). Speaks Marathi or Hindi. Hands are busy.

### 1.2 What the MVP does
| # | Capability | Priority |
|---|---|---|
| F1 | Phone on a stand captures sales hands-free from **scale display + banknotes + speech + UPI notifications** | P0 |
| F2 | Fusion engine turns those signals into one ledger entry (cash / UPI / udhaar) with confidence | P0 |
| F3 | Spoken readback in Marathi/Hindi + 5-second undo; low-confidence entries ask "बरोबर?" | P0 |
| F4 | Append-only, **hash-chained, hardware-key-signed** ledger; chain verification; tamper simulator | P0 |
| F5 | **Plausibility engine** incl. banknote serial replay detection → trust score | P0 (serial replay), P1 (others) |
| F6 | **Credit passport**: signed summary → QR code | P0 |
| F7 | **Lender web dashboard**: scans QR, verifies signature in browser, shows metrics, flags, illustrative eligibility | P0 |
| F8 | Device key attestation verified by Cloud Function, shown as badge on dashboard | P1 |
| F9 | Stock purchases (mandi bill photo → amount) for stock-vs-sales consistency | P1 |
| F10 | Udhaar (credit) book per customer | P1 |
| F11 | On-device LLM (Gemma via LiteRT-LM) for ambiguous fusion + Marathi/Hindi explanations | P1 |
| F12 | Performance HUD + thermal governor (latency, backend, thermal, battery/hr) | P0 (HUD), P1 (governor) |
| F13 | **Demo mode**: deterministic replay of recorded signals for a stage fallback | P0 |
| F14 | Lender challenge QR (anti-replay of old passports) | P2 |
| F15 | Full signed-ledger export + audit in dashboard | P2 |
| F16 | Item recognition from camera | **Out of scope** (items come from speech/price list only) |

### 1.3 Non-goals
- Generic product recognition, lending decisions, real bank/AA integration, iOS, multi-vendor accounts, cloud AI on the hot path.

---

## 2. Repository layout

```
dhandrishti/
├── CLAUDE.md                     # instructions for Claude Code
├── DhanDrishti_SPEC.md           # this file
├── THIRD_PARTY.md                # models, datasets, libraries + licences
├── README.md
├── shared/
│   └── test-vectors/             # cross-language golden vectors (Kotlin ↔ TS)
│       ├── canonical_json.json
│       ├── hash_chain.json
│       └── passport_sig.json
├── android/                      # Gradle project (Android Studio opens this)
│   ├── settings.gradle.kts
│   ├── build.gradle.kts
│   ├── gradle/libs.versions.toml
│   ├── core/                     # pure Kotlin/JVM module — no Android deps, fully unit-tested
│   │   └── src/main/kotlin/com/dhandrishti/core/
│   │       ├── model/            # data classes, enums
│   │       ├── json/             # CanonicalJson
│   │       ├── chain/            # HashChain, ChainVerifier
│   │       ├── crypto/           # Signer interface, DER<->P1363, Base64Url
│   │       ├── fusion/           # Signal types, TransactionWindow, FusionEngine
│   │       ├── speech/           # NumberParser (mr/hi/en), IntentParser
│   │       ├── plausibility/     # rules, TrustScorer
│   │       └── passport/         # PassportBuilder, QrCodec
│   └── app/                      # Android app module
│       └── src/main/java/com/dhandrishti/app/
│           ├── DhanDrishtiApp.kt
│           ├── di/               # Hilt modules
│           ├── data/             # Room DB, DAOs, repositories, DataStore
│           ├── security/         # KeystoreSigner, AttestationProvider
│           ├── capture/          # CaptureService (foreground), SignalBus
│           ├── camera/           # CameraX controller, MotionDetector, RoiCropper
│           ├── vision/           # ScaleReader impls, NoteDetector, SerialReader
│           ├── audio/            # AudioCapture, VadAsrPipeline, TtsSpeaker
│           ├── upi/              # UpiNotificationListener, UpiParsers
│           ├── llm/              # LlmClient (LiteRT-LM), prompts
│           ├── models/           # ModelManager (presence, checksum, paths)
│           ├── perf/             # PerfTracker, ThermalGovernor
│           ├── demo/             # DemoInjector, scenarios
│           ├── sync/             # Firestore sync (optional), WorkManager
│           └── ui/               # Compose screens, theme, navigation
├── web/                          # Lender dashboard (React + TS + Vite + Tailwind)
│   └── src/
│   ├── public/attestation-roots/ # Google hardware attestation root certificates (PEM)
│   └── src/
│       ├── lib/                  # canonicalJson.ts, qrCodec.ts, verify.ts, attestation.ts, eligibility.ts, firebase.ts
│       ├── views/                # ScanView, PassportView, AuditView, LoginView
│       └── components/
├── firebase.json, firestore.rules, firestore.indexes.json   # Hosting + Firestore only (no functions)
├── ml/
│   ├── currency/                 # banknote detector training (MediaPipe Model Maker)
│   ├── sevenseg/                 # optional 7-segment digit classifier
│   └── asr/                      # notes/scripts to obtain sherpa-onnx compatible ASR models
├── demo/
│   ├── scenarios/                # scripted signal sequences (JSON) + audio clips + images
│   └── DEMO_SCRIPT.md
└── tools/
    ├── fetch_models.ps1          # downloads model files (Windows)
    ├── push_models.ps1           # adb push to device
    └── checksums.txt
```

Package name: `com.dhandrishti.app`. Min SDK 29, target/compile SDK = latest stable available in Android Studio.

### 2.1 Android project origin
The team creates `android/` with the **Android Studio "Empty Activity" (Compose) wizard**: name `DhanDrishti`, package `com.dhandrishti.app`, min SDK 29, Kotlin DSL + version catalog, module `app`. Claude Code must **not** recreate or re-scaffold it. Keep the wizard's AGP, Kotlin and Gradle wrapper versions unless an upgrade is required; add the `core` module and dependencies on top. Git lives at the repository root (not inside `android/`).

### 2.2 Naming
"DhanDrishti" is a working name. Keep the user-visible name only in `strings.xml` (`app_name`, all locales), `web/index.html` title and a single `BRAND_NAME` constant in web code, so a rename touches few files. The package name stays `com.dhandrishti.app`.

---

## 3. Technology stack

### 3.1 Android
| Concern | Choice | Notes |
|---|---|---|
| Language/UI | Kotlin, Jetpack Compose (Material 3), Navigation Compose | |
| DI | Hilt | |
| Async | Coroutines + Flow | `SignalBus` is a `MutableSharedFlow<Signal>` |
| Storage | Room (append-only ledger), DataStore (settings) | |
| Serialization | kotlinx.serialization | Canonical JSON is **our own** serializer (§6.1) |
| Camera | CameraX: Preview + ImageAnalysis + ImageCapture | ImageAnalysis 640×480 YUV, `STRATEGY_KEEP_ONLY_LATEST` |
| OCR | ML Kit Text Recognition v2, **bundled** Latin model | Works offline |
| Banknote detection | MediaPipe Tasks Vision `ObjectDetector` with custom `inr_notes.tflite` | Trained with MediaPipe Model Maker (Apache-2.0). **Do not use Ultralytics YOLO (AGPL).** |
| VAD + ASR | sherpa-onnx Android (AAR from GitHub releases → `app/libs`) | Silero VAD + IndicConformer Marathi (and/or Hindi model) |
| TTS | Android `TextToSpeech` (mr-IN, hi-IN, fallback en-IN) | |
| On-device LLM | LiteRT-LM Kotlin API + Gemma (E2B-class `.litertlm`) | Backend preference NPU → GPU → CPU. Wrapped in `LlmClient`. |
| UPI capture | `NotificationListenerService` | User grants in system settings |
| Crypto | Android Keystore EC P-256, `SHA256withECDSA`, key attestation; StrongBox if available | |
| Integrity (P2) | Play Integrity API | Needs Play Console internal track |
| QR | ZXing core (generation) | |
| Background | Foreground service, types `camera|microphone` | Start only while app is in foreground |
| Sync (P1) | Firebase Firestore (region asia-south1) + App Check (Play Integrity provider in release, debug provider in dev) | Optional, never required for P0. Only uploads the attestation chain. |
| Perf | `PowerManager` thermal status + headroom, `BatteryManager`, custom `PerfTracker` | |

### 3.2 Web dashboard
React 19 + TypeScript + Vite + Tailwind v4 (same as SightLine), `@zxing/browser` for camera QR scan, Web Crypto API (`ECDSA P-256`), native `DecompressionStream('deflate-raw')`, `@peculiar/x509` + `asn1js` for in-browser attestation-chain verification, Firebase JS SDK (Auth, Firestore), Vitest. Deployed on **Firebase Hosting**.

### 3.3 Cloud (Firebase **Spark plan, no Cloud Functions**)
| Service | Use | Pri |
|---|---|---|
| Hosting | Lender dashboard | P0 |
| Firestore (asia-south1) | `devices/{keyFp}` = attestation chain uploaded once by the phone | P1 |
| Auth | Loan-officer login (email link or Google) | P1 |
| App Check | Only the genuine app may write to Firestore | P1 |
| Not used | Cloud Functions, Analytics, cloud AI on the capture path | — |

Attestation is verified **in the lender's browser** (§13). The chain is signed by Google, so a forged document in Firestore simply fails verification — the lender does not need to trust our server.

### 3.4 Models and assets
| Asset | File | Approx size | Licence (verify on model card) | Location on device |
|---|---|---|---|---|
| LLM | `gemma.litertlm` (Gemma E2B-class, LiteRT-LM format; NPU variant for the SoC if published, else generic) | ~2.6 GB | Check model card | `files/models/llm/` |
| VAD | `silero_vad.onnx` | ~2 MB | MIT | `files/models/asr/` |
| ASR Marathi | IndicConformer Marathi, sherpa-onnx compatible int8 export | ~130 MB | MIT (AI4Bharat) | `files/models/asr/mr/` |
| ASR Hindi (optional) | Hindi model (e.g. small Hindi/Hinglish model or Whisper-small-hi sherpa pack) | 30–360 MB | Check | `files/models/asr/hi/` |
| Banknote detector | `inr_notes.tflite` + `labels.txt` | ~5 MB | Our training; dataset licence must allow use | `files/models/vision/` |
| 7-seg digits (fallback) | `sevenseg.tflite` | ~1 MB | Our training | `files/models/vision/` |

`files/` = `context.getExternalFilesDir(null)` → `/sdcard/Android/data/com.dhandrishti.app/files/`. Models are **not** bundled in the APK. `ModelManager` checks presence + SHA-256 (from `tools/checksums.txt`) and shows a setup screen if missing. For the hackathon, `tools/push_models.ps1` uses `adb push`.

---

## 4. System architecture

```
                     ┌──────────────────────── CaptureService (foreground) ────────────────────────┐
 CameraX ──► MotionDetector ──(wake)──► ScaleReader ──► ScaleStable / ScaleZero ─┐                 │
        └──────────────────────────────► NoteDetector ─► NoteSeen ──► SerialReader (hi-res crop) ─┤
 AudioRecord ──► VAD ──► ASR ──► NumberParser + IntentParser ──► SpeechAmount / SpeechCue ────────┤
 UpiNotificationListener ──► UpiParsers ──► UpiCredit ────────────────────────────────────────────┤
 DemoInjector (demo mode) ────────────────────────────────────────────────────────────────────────┤
                                                                                     SignalBus ◄──┘
                                                                                         │
                                                         FusionEngine (TransactionWindow state machine)
                                                          │ high conf          │ mid conf         │ low
                                                          ▼                    ▼                  ▼
                                                    PendingCommit(5s undo)  LlmClient resolver   Unmatched log
                                                          │                    │ → confirm card + voice yes/no
                                                          ▼
                                    LedgerRepository.append()  ── CanonicalJson → payloadHash → entryHash → KeystoreSigner
                                                          │
                                         PlausibilityEngine (on append + nightly) → flags, TrustScore
                                                          │
                                         PassportBuilder → sign → QrCodec → QR on screen
                                                                                     │
                               Lender dashboard (browser): decode → inflate → canonicalize → WebCrypto verify
                                                         → fetch device attestation status (Firestore, optional)
```

---

## 5. Data model

### 5.1 Core enums (`core/model`)
```kotlin
enum class EntryType { SALE, UDHAAR_GIVEN, UDHAAR_REPAID, STOCK_PURCHASE, CORRECTION, DAY_OPEN, DAY_CLOSE, KEY_INIT }
enum class PaymentMode { CASH, UPI, UDHAAR, MIXED, UNKNOWN }
enum class CaptureSource { AUTO, VOICE_CONFIRMED, MANUAL, DEMO }
enum class SecurityLevel { STRONGBOX, TEE, SOFTWARE }
enum class Lang { MR, HI, EN }
```

### 5.2 Ledger payloads (what gets canonicalised + hashed)
All fields are integers, strings, booleans, arrays or objects. **No floats. Null fields are omitted.**

```kotlin
@Serializable data class SalePayload(
  val type: EntryType,                 // SALE | UDHAAR_GIVEN | UDHAAR_REPAID
  val tsMs: Long,                      // wall clock
  val monoMs: Long,                    // SystemClock.elapsedRealtime()
  val bootId: String,                  // Settings.Global.BOOT_COUNT or random per boot
  val amountPaise: Long,
  val mode: PaymentMode,
  val cashPaise: Long = 0, val upiPaise: Long = 0,
  val items: List<ItemLine> = emptyList(),
  val customerId: String? = null,      // local alias id, never a phone number
  val source: CaptureSource,
  val confidenceBp: Int,               // 0..10000 basis points
  val evidence: Evidence,
)
@Serializable data class ItemLine(val itemCode: String, val grams: Long? = null, val units: Int? = null, val ratePaisePerKg: Long? = null)
@Serializable data class Evidence(
  val scaleGrams: Long? = null,
  val notes: List<NoteEvidence> = emptyList(),   // denominations seen
  val speechAmountPaise: Long? = null,
  val speechIntent: String? = null,
  val upiAmountPaise: Long? = null,
  val upiRefHash: String? = null,                // HMAC of UPI ref, hex
  val sceneHash: String? = null,                 // 64-bit dHash of counter ROI at close, hex
  val llmUsed: Boolean = false,
)
@Serializable data class NoteEvidence(val denom: Int, val serialHash: String? = null) // serialHash = HMAC-SHA256(deviceSalt, serial) hex, first 32 chars
@Serializable data class StockPayload(val type: EntryType /*STOCK_PURCHASE*/, val tsMs: Long, val monoMs: Long, val bootId: String,
  val amountPaise: Long, val items: List<ItemLine>, val billImageHash: String?, val source: CaptureSource)
@Serializable data class CorrectionPayload(val type: EntryType /*CORRECTION*/, val tsMs: Long, val monoMs: Long, val bootId: String,
  val targetSeq: Long, val action: String /*VOID|AMEND*/, val newAmountPaise: Long? = null, val reason: String)
@Serializable data class DayPayload(val type: EntryType /*DAY_OPEN|DAY_CLOSE*/, val tsMs: Long, val monoMs: Long, val bootId: String,
  val dayKey: String /*yyyy-MM-dd*/, val totalsPaise: Map<String, Long> = emptyMap(), val count: Int = 0)
@Serializable data class KeyInitPayload(val type: EntryType /*KEY_INIT*/, val tsMs: Long, val keyFingerprint: String, val securityLevel: SecurityLevel, val appVersion: String)
```
Raw serials, raw speech text, customer names, images and audio are **never** in signed payloads.

### 5.3 Room entities (`app/data`)
```kotlin
@Entity(tableName = "ledger", indices = [Index(value = ["seq"], unique = true)])
data class LedgerEntity(
  @PrimaryKey val seq: Long,          // 0 = KEY_INIT genesis, strictly +1
  val entryId: String,                // UUID v4
  val type: String,
  val payloadJson: String,            // canonical JSON (exact bytes that were hashed, UTF-8)
  val payloadHashHex: String,
  val prevHashHex: String,
  val entryHashHex: String,
  val sigB64u: String,                // P1363 r||s, base64url
  val createdTsMs: Long,
)
@Entity(tableName = "local_notes")      // NOT signed, never exported
data class LocalNoteEntity(@PrimaryKey val entryId: String, val asrText: String?, val customerName: String?)
@Entity(tableName = "customers") data class CustomerEntity(@PrimaryKey val id: String, val displayName: String, val createdTsMs: Long)
@Entity(tableName = "serial_seen") data class SerialSeenEntity(@PrimaryKey val serialHash: String, val firstSeq: Long, val lastTsMs: Long, val count: Int)
@Entity(tableName = "flags") data class FlagEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val seq: Long?, val code: String, val severity: Int, val detail: String, val tsMs: Long)
@Entity(tableName = "price_list") data class PriceEntity(@PrimaryKey val itemCode: String, val nameMr: String, val nameHi: String, val ratePaisePerKg: Long)
@Entity(tableName = "unmatched") data class UnmatchedEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val tsMs: Long, val signalsJson: String, val reason: String)
```
Ledger rows are **insert-only** in app code (DAO exposes no update/delete). The tamper simulator (debug only) uses raw SQL on purpose.

---

## 6. Trust layer (exact formats — must match Kotlin ↔ TypeScript byte for byte)

### 6.1 Canonical JSON (`CanonicalJson`)
- Objects: keys sorted ascending by UTF-16 code unit (Kotlin `String.compareTo` == JS default sort for our ASCII keys). Keys must be ASCII.
- No whitespace. Separators `,` and `:` only.
- Omit properties whose value is null.
- Numbers: **integers only**, range ±(2^53−1). Throw on Float/Double.
- Strings: JSON escaping — `"` → `\"`, `\` → `\\`, U+0000–U+001F → `\b \f \n \r \t` or `\u00xx` (lowercase hex). Everything else raw UTF-8 (including Devanagari).
- Booleans `true`/`false`. Arrays keep order. Enums serialise as their name string.
- Output: UTF-8 bytes.
- Implement in Kotlin over a `JsonElement` tree (encode data class with kotlinx → `JsonElement` → canonical writer). Implement the same in `web/src/lib/canonicalJson.ts`.
- Golden vectors in `shared/test-vectors/canonical_json.json`; both sides' tests must pass them.

### 6.2 Hash chain
```
payloadBytes = canonicalJson(payload)
payloadHash  = SHA-256(payloadBytes)                                   // 32 bytes
entryHash    = SHA-256( ASCII("DD-ENTRY-v1") || u64be(seq) || prevHash || payloadHash )
prevHash(seq=0) = 32 zero bytes
signature    = ECDSA-P256-SHA256( message = entryHash )                // Android "SHA256withECDSA" over the 32-byte entryHash
store signature as P1363 (r||s, 64 bytes) base64url (convert from DER on device)
```
`seq=0` is always `KEY_INIT`. Appends happen in one serialized coroutine (`Mutex`) inside a Room transaction: read head → build → hash → sign → insert.

**Chain verification** (`ChainVerifier`, core, pure): for each row in seq order — recompute `payloadHash` from stored `payloadJson`, recompute `entryHash` from `(seq, prevHash, payloadHash)`, check `prevHash == previous.entryHash`, check seq contiguous, verify signature with the device public key. Returns `ChainReport(valid, firstBadSeq?, reason?)`.

### 6.3 Device key (`KeystoreSigner`)
- Alias `dd_signing_v1`. `KeyPairGenerator.getInstance("EC", "AndroidKeyStore")`, `KeyGenParameterSpec.Builder(alias, PURPOSE_SIGN).setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1")).setDigests(DIGEST_SHA256).setAttestationChallenge(challenge)`.
- Try `.setIsStrongBoxBacked(true)` first; on `StrongBoxUnavailableException` regenerate without it. Determine `SecurityLevel` via `KeyInfo.securityLevel` (API 31+) or `isInsideSecureHardware` fallback.
- No user-auth requirement on the key (signing must be automatic); app-level biometric gate protects passport generation instead (P1).
- `keyFingerprint` = hex SHA-256 of the 65-byte uncompressed public key point.
- Attestation chain = `keyStore.getCertificateChain(alias)` → list of DER → stored for sync. `challenge` = 32 random bytes generated at onboarding (or server nonce when online — P2).
- `deviceSalt` (for HMACs of serials/UPI refs) = 32 random bytes in EncryptedSharedPreferences/DataStore; never exported.

### 6.4 Tamper simulator (debug + demo)
Integrity screen button "Simulate edit attack": executes raw SQL changing `amountPaise` inside `payloadJson` of a chosen row (e.g. ₹120 → ₹1,200). Then "Verify chain" shows **Chain broken at entry #N — recorded amount altered after capture.** A "Restore" button reverts (debug only).

---

## 7. Capture pipelines

### 7.1 CaptureService
- `LifecycleService`, foreground with `FOREGROUND_SERVICE_TYPE_CAMERA or FOREGROUND_SERVICE_TYPE_MICROPHONE`; manifest permissions `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_CAMERA`, `FOREGROUND_SERVICE_MICROPHONE`, `CAMERA`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`.
- Started from the Home screen (app visible). Persistent notification: "DhanDrishti — हिशोब चालू आहे" with Pause action.
- Owns: camera controller, audio pipeline, fusion engine, perf tracker, thermal governor. Exposes state via a bound-service `StateFlow<LiveState>`.
- Keep screen on via the Home screen (`FLAG_KEEP_SCREEN_ON`) during demo; service works with screen off where the OS allows.

### 7.2 Camera & ROI
- Onboarding calibration: live preview; vendor (or teammate) drags two rectangles: **Scale display ROI** and **Cash/counter ROI**. Stored normalised (0..1) in DataStore. Test button reads the scale once.
- `MotionDetector`: downscale Y plane of counter ROI to 64×48, mean absolute difference vs exponential running background (α=0.05). `motion = mad > T` (T calibrated: idle mean + 4σ during calibration, default 12). States: `IDLE` (analyse 1 fps for motion only) → `ACTIVE` (run detectors at the governor's fps, default 5) → back to IDLE after 3 s without motion and scale at zero.

### 7.3 ScaleReader (interface) — P0
```kotlin
interface ScaleReader { suspend fun read(roiBitmap: Bitmap): ScaleReading? } // grams + confidenceBp
```
- `MlKitScaleReader`: preprocess (grayscale, contrast stretch, optional invert, upscale ×2), ML Kit OCR, keep tokens matching `^\d{1,3}([.,]\d{1,3})?$`, choose the largest-area numeric block. Unit from settings (kg default → grams = value×1000).
- Stability filter (in `ScaleStabilizer`): emit `ScaleStable(grams)` when the same value (±5 g) is read in ≥3 consecutive frames spanning ≥600 ms; emit `ScaleZero` when value is 0 (or unreadable + no motion) for ≥1 s after a stable weight.
- `SevenSegScaleReader` (P1 fallback): per-digit classifier on segmented digits from `ml/sevenseg`. Choose implementation via setting; auto-switch if ML Kit success rate < 70 % during calibration.

### 7.4 NoteDetector — P0
- MediaPipe `ObjectDetector` (`RunningMode.LIVE_STREAM` or `IMAGE` on ROI crops), `scoreThreshold 0.6`, `maxResults 6`. Labels: `10,20,50,100,200,500`.
- `NoteTracker`: IoU (>0.4) association across frames → stable `trackId`; a track becomes a `NoteSeen(denom, trackId)` after ≥3 detections in ≥400 ms. Count each track once per transaction window.
- Until the custom model is trained, `FakeNoteDetector` (demo/debug only) clearly labelled.

### 7.5 SerialReader — P0 (demo gesture), P1 (in-the-wild)
- Trigger: a tracked note's box width ≥ 35 % of frame width and stable for 500 ms ("show the note to the phone" gesture).
- Take an `ImageCapture` still (max resolution), crop the box (+10 % margin), run ML Kit OCR on the crop, normalise (uppercase, remove spaces/punctuation, O→0 only in digit positions).
- Accept pattern `^[0-9][A-Z]{2}[0-9]{6}$` (Indian note number panel; **verify against real notes** and extend if needed). Read both number panels if visible; accept if one matches.
- `serialHash = HMAC-SHA256(deviceSalt, serial)` hex. Attach to the `NoteSeen` signal. Never store the raw serial.

### 7.6 Audio pipeline — P0
- `AudioRecord` 16 kHz mono PCM16, 30 ms frames, `VOICE_RECOGNITION` source.
- sherpa-onnx `Vad` (Silero) → speech segments (min 300 ms, max 8 s) → sherpa-onnx `OfflineRecognizer` with the language model selected in settings (mr default, hi optional; P2: run both and keep higher-confidence parse).
- Transcript → `NumberParser` + `IntentParser` (core, pure) → emits `SpeechAmount` and/or `SpeechCue`.
- Store transcript only in `local_notes` (never signed, never exported).

### 7.7 NumberParser + IntentParser (core) — P0
- Input: transcript (Devanagari or Latin). Normalise: Devanagari digits ०-९ → 0-9, remove punctuation, lowercase Latin.
- Numbers: implement complete word tables **0–100 for Marathi and Hindi** (both languages have irregular forms for every number — do not generate by rule), plus multipliers: सौ/शे/शंभर (100), हज़ार/हजार (1000), and English words; support "डेढ़/दीड" (1.5×), "ढाई/अडीच" (2.5×), "साडे/साढ़े" (+0.5 multiplier rules) for hundreds/thousands; digits with optional `₹`, `रु`, `रुपये`, `रुपया`, `rs`. Also "पन्नास-साठ" style ranges → take the last number.
- Amount sanity: 100 paise ≤ amount ≤ ₹50,000; else drop.
- Intent keywords (extendable JSON in assets):
  - `CASH`: रोख, कॅश, नगद, नकद, cash, छुट्टा/चुट्टा (change)
  - `UPI`: फोनपे, phonepe, gpay, गूगल पे, paytm, ऑनलाइन, स्कॅन, upi
  - `UDHAAR` (credit given): उधार, उधारी, लिहून ठेव, लिख दो, खाते में, बाकी ठेव
  - `REPAID`: उधार दिले, बाकी दिले, चुकता, जमा
  - `DONE` cue: झाले, झालं, हो गया, दिया, done, ठीक
  - `YES` cue: हो, होय, हाँ, हां, बरोबर, सही, yes · `NO` cue: नाही, नहीं, नको, चूक, no · `CANCEL` cue: रद्द, कॅन्सल, cancel
- Customer name (optional): token immediately before ला/ना (mr) or को (hi) or after "from"; match against `customers` table with fuzzy (Levenshtein ≤2); unknown names → create on confirmation.
- Output confidence: start 0.8; −0.2 if number came from a word-form with an ambiguous parse; −0.2 if multiple different amounts in one utterance.
- Unit tests: ≥60 utterances per language in `core/src/test/resources/speech_cases.json`.

### 7.8 UPI notifications — P0
- `UpiNotificationListener : NotificationListenerService`. Package allowlist (verify on a real device; make configurable): `com.phonepe.app`, PhonePe Business app, `com.google.android.apps.nbu.paisa.user` (Google Pay), `net.one97.paytm`, Paytm for Business, BHIM, and our own package (for the simulator).
- Parse title+text+bigText with per-app regexes; generic fallback: `(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)` together with a received/credited keyword (`received|credited|प्राप्त|मिळाले|जमा`). Ignore "sent/paid/debited".
- Emit `UpiCredit(paise, payerName?, refHash?, pkg)`. Dedupe: same amount within 60 s from the same package.
- **UPI simulator** (debug/demo): posts a realistic "Received ₹120 from Ramesh" notification from our own app channel.

### 7.9 Signals (core)
```kotlin
sealed interface Signal { val tsMs: Long }
data class ScaleStable(override val tsMs: Long, val grams: Long, val confBp: Int) : Signal
data class ScaleZero(override val tsMs: Long) : Signal
data class NoteSeen(override val tsMs: Long, val denom: Int, val trackId: Long, val confBp: Int, val serialHash: String?) : Signal
data class SpeechAmount(override val tsMs: Long, val paise: Long, val intent: Intent, val customerId: String?, val confBp: Int) : Signal
data class SpeechCue(override val tsMs: Long, val cue: Cue) : Signal            // DONE, YES, NO, CANCEL
data class UpiCredit(override val tsMs: Long, val paise: Long, val payerName: String?, val refHash: String?, val pkg: String) : Signal
data class MotionChange(override val tsMs: Long, val active: Boolean) : Signal
data class SceneSnapshot(override val tsMs: Long, val dHashHex: String) : Signal
```

---

## 8. FusionEngine (core) — P0

### 8.1 Transaction window state machine
- **IDLE → OPEN** on the first `ScaleStable`, `NoteSeen`, `SpeechAmount` or `UpiCredit`.
- While OPEN, collect signals. **Close** when the first of:
  1. `SpeechCue(DONE)`;
  2. `UpiCredit` received (wait 1.5 s grace for more signals);
  3. `ScaleZero` and no motion for 3 s;
  4. 15 s max window.
- `SpeechCue(CANCEL)` discards the window.
- At close, request a `SceneSnapshot` (dHash of counter ROI) to attach as evidence.

### 8.2 Resolution rules (deterministic, in this order)
Let `upi` = sum of UpiCredit, `notes` = sum of unique tracked note denominations ×100 paise, `spoken` = last SpeechAmount, `est` = rate × grams if a price list entry is known for the spoken item.

| Case | Result | Base confidence |
|---|---|---|
| `upi` present, no notes | SALE, mode UPI, amount = `upi` | 0.95 |
| `upi` + notes | SALE, MIXED, amount = `upi + (spoken - upi if spoken > upi else notes)` | 0.75 |
| spoken intent UDHAAR | UDHAAR_GIVEN, amount = `spoken` (customer required → else confirm) | 0.80 |
| spoken intent REPAID | UDHAAR_REPAID, amount = `spoken` (mode CASH unless UPI present) | 0.80 |
| spoken + notes, `notes ≥ spoken` and `notes - spoken < smallest note in window` | SALE CASH, amount = `spoken` (change given) | 0.90 |
| spoken + notes, inconsistent | SALE CASH, amount = `spoken` | 0.55 |
| spoken only | SALE CASH, amount = `spoken` | 0.70 |
| notes only | SALE CASH, amount = `notes` | 0.55 |
| weight only (+ price list) | SALE CASH, amount = `est` | 0.40 |
| nothing usable | → Unmatched log | — |

Adjustments: if `est` exists and `|amount − est| / est > 0.35` → −0.20. Average in the signals' own `confBp` (weight 0.3). Clamp 0..1.

### 8.3 Commit policy
- `conf ≥ 0.75` → **PendingCommit**: TTS readback ("₹120 रोख नोंदवले") + undo chip for 5 s; commit to ledger after 5 s unless `NO`/`CANCEL`/tap-undo.
- `0.50 ≤ conf < 0.75` → if LLM available, call resolver (§9.2, 4 s timeout). If result conf ≥ 0.75 → PendingCommit with `llmUsed=true`; else **Confirm**: card on screen + TTS question ("₹120 रोख, बरोबर?") → listen 6 s for YES/NO; YES → commit with `source = VOICE_CONFIRMED`; NO → open the manual edit sheet.
- `conf < 0.50` → Unmatched log (visible in a "Check these" list; vendor can convert to a MANUAL entry).
- MANUAL entries are allowed (one big "+" button, numeric keypad) but are tagged and counted by plausibility.

### 8.4 Tests
Table-driven scenario tests in `core/src/test/resources/fusion_scenarios.json` (≥25 cases incl. change-giving, UPI+cash, udhaar with name, cancel, timeout, conflicting signals).

---

## 9. On-device LLM — P1

### 9.1 LlmClient
```kotlin
interface LlmClient {
  val backend: StateFlow<String>          // "NPU" | "GPU" | "CPU" | "UNAVAILABLE"
  suspend fun warmUp()
  suspend fun complete(system: String, user: String, maxTokens: Int = 256, timeoutMs: Long = 4000): String?
}
```
- `LiteRtLmClient`: follow the official LiteRT-LM Kotlin guide (engine config with model path + backend; create a conversation/session per request). Try NPU → GPU → CPU; record the chosen backend for the Perf HUD. Load lazily on first need and keep warm while the service runs; unload on `THERMAL_STATUS_SEVERE` or memory trim.
- `NoopLlmClient` when the model is missing — app must still work.

### 9.2 Prompt: fusion resolver (output strict JSON)
System:
```
You convert shop-counter signals into one ledger entry for an Indian fruit and vegetable vendor.
Return ONLY a JSON object, no prose:
{"type":"SALE|UDHAAR_GIVEN|UDHAAR_REPAID|NONE","mode":"CASH|UPI|MIXED|UDHAAR","amountPaise":<integer>,"confidenceBp":<0-10000>,"reason":"<max 12 words>"}
Rules: amounts are integers in paise. Never invent an amount not supported by the signals.
If signals conflict and cannot be reconciled, return type NONE.
```
User: the window's signals as compact JSON (no raw speech text beyond the parsed amount/intent; include the transcript only if the vendor enabled "use speech text for AI" — default on, stays on device).
Validate with kotlinx (`ignoreUnknownKeys=false`); on parse failure retry once with "Return valid JSON only."; then give up → Confirm card.

### 9.3 Prompt: explanations (Marathi/Hindi)
- Passport explainer: input = passport metrics + flags; output ≤ 80 words in the vendor's language, simple words, explaining what the bank will see and why the score is what it is.
- Daily summary (spoken at DAY_CLOSE): ≤ 40 words.
- Templates live in `app/src/main/assets/prompts/*.txt`.

---

## 10. Plausibility engine & trust score — P0/P1

Runs on every append (cheap rules) and at DAY_CLOSE / before passport generation (full pass). Pure Kotlin in `core/plausibility`.

| Code | Rule | Severity / penalty | Pri |
|---|---|---|---|
| `CHAIN_BROKEN` | ChainVerifier fails | fatal → score 0, passport blocked | P0 |
| `REPLAYED_NOTE` | a `serialHash` already seen as incoming within 24 h (from `serial_seen`) | −8 each (cap −40) | P0 |
| `DUPLICATE_SCENE` | sceneHash Hamming distance ≤ 5 to another sale's sceneHash the same day and ≥ 3 such pairs | −10 | P1 |
| `BURST` | sales in any 60 s > max(4, vendor p99 per minute over last 14 days) | −5 per burst (cap −20) | P1 |
| `CLOCK_ROLLBACK` | `tsMs` < previous `tsMs` − 60 s, or wall/monotonic delta mismatch within same bootId > 2 min | −15 | P0 |
| `MANUAL_HEAVY` | manual entries > 15 % of period sales value | −10 (−20 if > 35 %) | P0 |
| `STOCK_MISMATCH` | period sales > 3.0 × period stock purchases (when ≥ 7 days of stock data) | −15 | P1 |
| `PRE_LOAN_SPIKE` | last-7-day avg > 1.8 × previous-21-day avg | −10 | P1 |
| `CASH_SHARE_SHIFT` | 7-day cash share deviates > 3σ from 28-day history | −5 | P2 |
| `OFF_HOURS` | > 10 % of sales outside learned operating hours | −5 | P2 |
| `LOW_HISTORY` | < 14 active days | not a penalty; band capped at MEDIUM | P0 |

`trustScore = clamp(100 − Σ penalties, 0, 100)`. Bands: **HIGH ≥ 80**, **MEDIUM 60–79**, **LOW < 60**. Each flag stores a human-readable detail; the dashboard and the vendor's Integrity screen show them.

---

## 11. Credit passport — P0

### 11.1 Payload (canonical JSON, integers only)
```json
{
  "v": 1,
  "pid": "uuid",
  "issuedAtMs": 0,
  "expiresAtMs": 0,
  "period": {"fromDay": "2026-11-20", "toDay": "2026-12-19"},
  "vendor": {"alias": "Sunita V.", "category": "FRUIT_VEG_CART", "city": "Pune"},
  "metrics": {
    "activeDays": 26,
    "totalSalesPaise": 0,
    "avgDailySalesPaise": 0,
    "medianDailySalesPaise": 0,
    "p10DailySalesPaise": 0,
    "salesCount": 0,
    "cashShareBp": 0,
    "upiShareBp": 0,
    "stockPurchasesPaise": 0,
    "udhaarOutstandingPaise": 0,
    "udhaarRepaymentBp": 0
  },
  "integrity": {
    "chainValid": true,
    "chainLength": 0,
    "chainHeadHash": "hex",
    "manualShareBp": 0,
    "flags": {"REPLAYED_NOTE": 0, "BURST": 0},
    "trustScore": 92,
    "band": "HIGH"
  },
  "device": {"keyFp": "hex", "securityLevel": "TEE", "appVersion": "1.0.0"},
  "challenge": "optional, lender-provided (P2)"
}
```
Expiry = 30 days. Biometric/PIN prompt before generating (P1).

### 11.2 Signature
`message = ASCII("DD-PASSPORT-v1\n") || canonicalJson(payload)`; `sig = ECDSA-P256-SHA256(message)` with the device key → P1363 64 bytes.

### 11.3 QR encoding (`QrCodec`, Kotlin + TS)
```
"DD1." + b64u(deflateRaw(canonicalJsonBytes)) + "." + b64u(pubKeyRaw65) + "." + b64u(sigP1363)
```
- Kotlin: `Deflater(Deflater.BEST_COMPRESSION, /*nowrap=*/true)`. Web: `new DecompressionStream('deflate-raw')`.
- Expected length ≈ 700–900 chars → QR byte mode, ECC level M. Render ≥ 300 dp with white quiet zone; brightness to max while shown.
- The public key in the QR proves integrity of the payload only. Binding the key to a genuine device comes from the attestation record (§12.3).

### 11.4 Illustrative eligibility (dashboard only, clearly labelled "illustrative, not a lending decision")
```
monthlyRevenue = avgDailySales × min(activeDays, 26)
base = 0.25 × monthlyRevenue
multiplier = HIGH 1.0 | MEDIUM 0.6 | LOW 0
suggestedLimit = min(₹50,000, round_down_to_500(base × multiplier))
```

---

## 12. Lender dashboard (`web/`) — P0

### 12.1 Routes
- `/` Scan: camera QR scan (`@zxing/browser`) + "paste QR text" fallback + "upload image" fallback.
- `/passport` Result view (state passed in memory; nothing stored unless the officer clicks "Save" — P2).
- `/audit` (P2): upload exported signed ledger (JSON lines), recompute chain, show report.
- `/login` (P1): Firebase Auth email link for loan officers.

### 12.2 Verification steps (`verify.ts`) — show each as a checklist item with ✅/❌
1. Parse `DD1.` format; base64url-decode parts.
2. Inflate → payload bytes; parse JSON.
3. Re-canonicalise and compare with inflated bytes (must be identical).
4. `crypto.subtle.importKey('raw', pub65, {name:'ECDSA', namedCurve:'P-256'}, false, ['verify'])`.
5. `crypto.subtle.verify({name:'ECDSA', hash:'SHA-256'}, key, sig64, message)`.
6. `keyFp == SHA-256(pub65)` hex matches `device.keyFp`.
7. Not expired.
8. (Online) fetch `devices/{keyFp}` from Firestore and **verify the attestation chain in the browser** (§13.2) → "Device attested: TEE/StrongBox ✅", "Attestation invalid ❌" or "Attestation not synced ⚠️". Passport signature verification (steps 1–7) must work fully offline.

### 12.3 Passport view layout
Header: vendor alias, category, period, **Signature valid** badge, **Device attestation** badge. Metric cards (avg daily sales, active days, cash/UPI split, udhaar repayment). Trust score gauge + band + list of flags with explanations. Daily sales sparkline is **not** available (passport holds only aggregates) — show distribution stats instead. Illustrative eligibility box. Footer: "Raw customer data and recordings are never shared. Data is tamper-evident, scored for consistency."

---

## 13. Firebase backend (Spark plan) — P1

### 13.1 Firestore document `devices/{keyFp}`
```json
{
  "keyFp": "hex sha-256 of 65-byte public key",
  "certChain": ["base64 DER leaf", "base64 DER intermediate", "...", "base64 DER root"],
  "challengeB64": "base64 of the 32-byte attestation challenge",
  "packageName": "com.dhandrishti.app",
  "appVersion": "1.0.0",
  "uploadedAt": "<serverTimestamp>"
}
```
No raw ledger data, transcripts, names or images are ever written to Firestore.

### 13.2 In-browser attestation verification (`web/src/lib/attestation.ts`)
1. Decode the chain with `@peculiar/x509`. Verify each certificate's signature with the next certificate's public key, and validity dates.
2. The last certificate's public key must equal one of the Google hardware attestation roots in `web/public/attestation-roots/` (download the current roots from the Android key-attestation documentation; record source and date in `THIRD_PARTY.md`).
3. SHA-256 of the leaf's 65-byte EC public key == `keyFp` == passport `device.keyFp`.
4. Parse the Key Attestation extension, OID `1.3.6.1.4.1.11129.2.1.17` (ASN.1 `KeyDescription`, via `asn1js`): read `attestationSecurityLevel` (0 Software, 1 TEE, 2 StrongBox), `attestationChallenge` (must equal `challengeB64`), and from `softwareEnforced.attestationApplicationId` the package name (must be `com.dhandrishti.app`) and signing-certificate digest (compare with `VITE_APP_CERT_SHA256` from env; skip with a warning in debug builds).
5. P2: check Google's attestation revocation status list.
6. Result: `{status: "VALID"|"INVALID"|"MISSING", securityLevel, reason?}` → badge.
Unit-test with a real chain captured from a test device (saved in `web/src/lib/__fixtures__/`).

### 13.3 Firestore rules
```
rules_version = '2';
service cloud.firestore {
  match /databases/{db}/documents {
    match /devices/{fp} {
      allow read: if true;                                  // public: contains only certs + metadata
      allow create: if request.resource.id == fp
                    && request.resource.data.keyFp == fp
                    && request.resource.data.certChain is list
                    && request.resource.data.certChain.size() >= 2
                    && request.resource.data.certChain.size() <= 6;
      allow update, delete: if false;                       // create-once
    }
    match /{document=**} { allow read, write: if false; }
  }
}
```
Enforce App Check on Firestore in the Firebase console once the app is registered (debug tokens for development builds).

### 13.4 App sync
`AttestationSyncWorker` (WorkManager, `NetworkType.CONNECTED`, exponential backoff) uploads `devices/{keyFp}` once after KEY_INIT; stores "synced" in DataStore. Failure never blocks capture or passport generation.

### 13.5 Hosting
`firebase.json`: Hosting serves `web/dist` with SPA rewrite to `/index.html`; Firestore rules/indexes deployed from the repo root. Deploy: `npm run build` in `web/`, then `firebase deploy --only hosting,firestore`.

---

## 14. App screens (Compose)

| Screen | Content | Pri |
|---|---|---|
| Onboarding 1 — Language | मराठी / हिंदी / English | P0 |
| Onboarding 2 — Shop | alias, category (fixed FRUIT_VEG_CART), city | P0 |
| Onboarding 3 — Permissions | camera, mic, notifications, notification-listener deep link; plain-language reasons | P0 |
| Onboarding 4 — Secure key | generates key, shows "Secure hardware: StrongBox/TEE", writes KEY_INIT | P0 |
| Onboarding 5 — Models | presence/size/checksum per model; instructions for adb push | P0 |
| Onboarding 6 — Calibrate | draw ROIs, test scale read, ambient motion baseline | P0 |
| Onboarding 7 — Price list | 10 common items with ₹/kg (voice or keypad), optional | P1 |
| Home / Live | big status pill (● Listening / Paused), today total (cash/UPI/udhaar), last 5 entries with source icons + confidence, pending-commit chip with Undo, confirm cards, "+" manual entry, Pause | P0 |
| Ledger | by day; entry detail with evidence, seq, hash prefix, signature ✓ | P0 |
| Udhaar book | customers, balances, history | P1 |
| Stock | add purchase: photo of bill → OCR → amount (+ LLM extraction P1) | P1 |
| Passport | period picker, trust score + flags, LLM explanation (P1), QR full-screen | P0 |
| Integrity | Verify chain, chain stats, flags list, tamper simulator (debug/demo) | P0 |
| Perf HUD (overlay toggle) | per-stage latency (OCR, detector, ASR, fusion, sign), detector fps, LLM backend, thermal status/headroom, battery %/h, memory | P0 |
| Settings | language, ASR model, scale unit, demo mode, perf HUD, export | P0 |

UI rules: readable at arm's length on a stand — minimum 20 sp body, 48 sp totals, high-contrast light theme for sunlight, large touch targets (≥ 56 dp), icons + Devanagari text, every automatic action also spoken. Strings in `values/`, `values-mr/`, `values-hi/`.

---

## 15. Performance, power, thermal

### 15.1 Budgets (measure on device; report in HUD and README)
| Metric | Target |
|---|---|
| Sale close → ledger write (rules path) | P50 ≤ 1.5 s |
| Sale close → ledger write (LLM path) | P50 ≤ 4 s |
| Keystore sign per entry | ≤ 150 ms (TEE), ≤ 600 ms (StrongBox) |
| Idle (no motion) CPU | ≤ 5 % |
| Battery drain while active | ≤ 6 %/h on the iQOO 16 |
| Note detector | ≥ 5 fps active |
| ASR real-time factor | ≤ 0.5 |

### 15.2 ThermalGovernor — P1
Listen to `PowerManager.addThermalStatusListener` and poll `getThermalHeadroom(10)` every 10 s.
| Level | Detector fps | OCR fps | LLM | ASR |
|---|---|---|---|---|
| NONE/LIGHT | 5 | 3 | on | on |
| MODERATE | 3 | 2 | on-demand only | on |
| SEVERE+ | 1 | 1 | unloaded | on |
Also downgrade when battery saver is on or battery < 20 %.

### 15.3 PerfTracker
Ring buffers of stage timings; exports a CSV ("Export perf log") for the pitch slide.

---

## 16. Privacy & security
- Raw camera frames and audio are processed in memory and discarded immediately; only derived numbers, hashes (dHash, HMACs) and transcripts (local only) persist.
- Transcripts, customer names and images are never in signed payloads, passports or Firestore.
- Optional "AI ledger active" sign graphic (Settings → Show sign) for the cart.
- Device salt and key never leave the device. No analytics SDKs. No network calls on the capture path (verify with airplane mode).
- Data export only by explicit user action.

---

## 17. Demo mode — P0

### 17.1 DemoInjector
Reads `demo/scenarios/*.json` (copied into app assets) and emits timed `Signal`s onto the `SignalBus` with `source=DEMO`. Optional: feeds pre-recorded WAV clips through the real ASR and still images through the real OCR/detector ("semi-live" mode) so the AI actually runs.

Scenario format:
```json
{"name":"stage_main","steps":[
  {"atMs":0,"signal":{"kind":"ScaleStable","grams":1500,"confBp":9000}},
  {"atMs":900,"signal":{"kind":"NoteSeen","denom":200,"trackId":1,"confBp":9200}},
  {"atMs":1800,"signal":{"kind":"SpeechAmount","paise":12000,"intent":"CASH","confBp":8500}},
  {"atMs":2200,"signal":{"kind":"SpeechCue","cue":"DONE"}}
]}
```

### 17.2 Stage script (90 s) → `demo/DEMO_SCRIPT.md`
1. Airplane mode ON (show it). Phone on stand, Live screen + Perf HUD.
2. Put tomatoes on the scale, hand over a ₹200 note, say "रमेश, एकशे वीस झाले" → spoken readback "₹120 रोख नोंदवले", entry appears.
3. UPI sale via the simulator notification → "₹80 UPI".
4. "शामला उधार पन्नास लिहून ठेव" → udhaar entry.
5. Replay attack: show the **same** ₹200 note again as a new sale → entry gets flagged `REPLAYED_NOTE`, trust score drops.
6. Integrity → Simulate edit attack (₹120 → ₹1,200) → Verify chain → **broken at #N**. Restore.
7. Passport → QR. Laptop dashboard scans it → Signature valid ✅, metrics, trust score, flags, illustrative limit.
Backup: the same sequence via DemoInjector + a recorded video.

---

## 18. Testing strategy
| Layer | Tests |
|---|---|
| core | CanonicalJson golden vectors; HashChain build + tamper detection; DER↔P1363; NumberParser (≥60 cases per language); IntentParser; FusionEngine scenarios (≥25); Plausibility rules; Passport builder; QrCodec round-trip |
| cross-language | `shared/test-vectors/*.json` consumed by **both** `core` (JUnit) and `web` (Vitest): canonical bytes hex, SHA-256s, a passport QR string signed with a fixed test key that must verify in TS |
| app (instrumented) | Keystore key gen + sign + verify; Room append transaction; ChainVerifier over Room; NotificationListener parser with sample notifications |
| web | verify.ts happy path + every failure (bad sig, altered payload, expired, wrong fp); attestation.ts with a recorded real chain + tampered chain + wrong root |
| rules | Firestore rules tested with the Firebase Emulator Suite (create-once, no update) |
| device | Airplane-mode run; 60-minute soak with perf log; thermal behaviour |

Commands (Windows PowerShell):
```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
cd android
.\gradlew.bat :core:test --no-daemon
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug --no-daemon
adb install -r app\build\outputs\apk\debug\app-debug.apk
cd ..\web; npm install; npm run typecheck; npm test -- --run; npm run build
```

---

## 19. Build phases (implement in order; each ends with green tests + a commit)

| Phase | Deliverable | Definition of done |
|---|---|---|
| **1. Skeleton** | On top of the wizard project (§2.1): add `core` module, Hilt, Room, Navigation, DataStore, Compose shell with all screens empty; web Vite app; `firebase.json` + `firestore.rules` (Hosting + Firestore only); root `.gitignore`, `README.md`, `THIRD_PARTY.md`, `shared/test-vectors/` | App launches on the phone; web builds; commands in §18 pass |
| **2. Trust core** | CanonicalJson, HashChain, ChainVerifier, DER↔P1363, KeystoreSigner, Room ledger, KEY_INIT, Integrity screen + tamper simulator, manual "+" entry | Manual entries append; Verify ✅; simulator → broken at #N; golden vectors pass |
| **3. Passport end-to-end** | Aggregates, PassportBuilder, QrCodec, Passport screen; web Scan + verify + Passport view; deploy dashboard to Firebase Hosting | Scanning the phone QR on the laptop (hosted URL) shows Signature valid ✅ with correct metrics (using manual entries) |
| **4. UPI** | NotificationListener, parsers, simulator, FusionEngine minimal (UPI path) | Simulated UPI notification → auto ledger entry with readback |
| **5. Speech** | Audio capture, sherpa-onnx VAD+ASR, NumberParser/IntentParser, TTS readback, YES/NO confirm | Spoken "एकशे वीस झाले" → ₹120 cash entry; udhaar with name works |
| **6. Camera + scale** | CaptureService, CameraX, ROI calibration, MotionDetector, ScaleReader + stabilizer | Stable weight emitted reliably on the real scale; idle CPU within budget |
| **7. Full fusion** | All rules of §8, pending commit/undo, confirm cards, unmatched list | All fusion scenario tests pass; live multi-signal sale works |
| **8. Notes + serials** | ML training in `ml/currency`, NoteDetector + tracker, SerialReader, `serial_seen`, REPLAYED_NOTE | Same note shown twice → flag on the 2nd sale |
| **9. Plausibility** | All P0/P1 rules, trust score, flags UI, passport integrity block | Unit tests per rule; score shown on phone and dashboard |
| **10. LLM** | LiteRtLmClient, resolver + explanation prompts, backend reporting | Mid-confidence windows resolved; works with model absent (Noop) |
| **11. Perf & thermal** | PerfTracker, HUD, ThermalGovernor, perf CSV export | HUD shows live numbers; governor reacts to thermal status |
| **12. Demo mode** | DemoInjector, stage scenario, DEMO_SCRIPT.md | Full stage script runs deterministically in airplane mode |
| **13. Attestation (P1)** | AttestationSyncWorker, Firestore rules + App Check, `attestation.ts` in-browser verification, dashboard badge, officer login (Firebase Auth) | Real device shows "Device attested: TEE/StrongBox ✅"; a tampered chain shows ❌ |
| **14. Polish** | Onboarding, Marathi/Hindi strings, stock + udhaar screens, README with measured numbers | Fresh install → onboarding → live capture without developer help |

---

## 20. Risks & fallbacks
| Risk | Fallback |
|---|---|
| Scale is a 7-segment LCD that ML Kit misreads | Calibrate ROI tightly + preprocessing; switch to SevenSegScaleReader; demo with a scale whose display reads well |
| No NPU build of the LLM for the iQOO 16's SoC | GPU backend; LLM is off the hot path anyway |
| Marathi ASR accuracy poor in a noisy hall | Close-talk position, VAD threshold tuning, Hindi model option, YES/NO confirmation, DemoInjector semi-live audio |
| Banknote model not trained in time | FakeNoteDetector in demo mode (labelled), serial OCR still real on the close-up gesture |
| Serial OCR fails on stage lighting | Hold note close under a lamp; pre-tested note; fallback scenario |
| Notification formats differ on the device | Configurable regex + simulator for the demo |
| Thermal throttling | ThermalGovernor; event-triggered pipeline |
| Model files too large for quick setup | `push_models.ps1`; keep a USB-C drive with models |

---

## 21. Open items to confirm (team)
1. Organisers: is pre-training the banknote model / collecting datasets before the build window allowed?
2. Which digital scale model will be used at the demo (test its display with OCR early)?
3. Final app name and icon.
4. Which UPI apps' notifications to support first (test on the team's phones).
5. Firebase project creation on the Spark plan, Firestore in asia-south1 (needed from Phase 3 for Hosting).
6. Final product name (§2.2).
