# Build log

## Phase 1 — Skeleton
- Converted the wizard project in place (team decision): the Gradle project moved from the repo root into `android/`,
  package `com.example.vouchai` → `com.dhandrishti.app`, minSdk 24 → 29, Views/AppCompat → Jetpack Compose.
  `CLAUDE.md` and the spec moved from `app/` to the repo root.
- Kept AGP 9.5.3 and Gradle 9.6.0. **compileSdk raised 37.0 → 37.2**, because Compose BOM 2026.12.00 needs 37.1+.
- AGP 9 built-in Kotlin, with KGP pinned to 2.4.0. Added the `core` module (pure Kotlin/JVM), Hilt 2.61, KSP 2.3.15,
  Room 2.8.5 (all spec entities, an insert-only ledger DAO), DataStore settings, Navigation Compose with every screen as a placeholder.
- Web: Vite 8 + React 19 + TS 5.9 + Tailwind v4 + Vitest 4.1. Vitest 5, jsdom and react-router need Node 22+;
  the local Node is 20.19, so those were avoided (the router is a small in-house one).
- Firebase: `firebase.json` (Hosting + Firestore only), `firestore.rules` (spec §13.3), empty indexes.
- Tests: `:core:test` ✅, `:app:testDebugUnitTest` ✅, `:app:assembleDebug` ✅, web typecheck/test/build ✅.
- Note: on Windows, run Vitest from a `C:\…` path (upper-case drive). A lower-case `c:` cwd makes Vitest load twice
  and fail with "failed to find the current suite".
- Needs team: install the APK on a phone to confirm it launches.

## Phase 2 — Trust core
- core: `CanonicalJson` (spec §6.1), `HashChain` + `ChainVerifier` (spec §6.2), DER↔P1363, P-256 verify, `Hex`/`B64u`/`Hmac`,
  all payload types (spec §5.2), `LedgerView` (applies VOID/AMEND corrections, day totals, udhaar balances), `Money` (paise only).
- Golden vectors generated in `shared/test-vectors/` (`canonical_json.json`, `hash_chain.json`). Kotlin passes them and the
  independent TS implementation (`web/src/lib/canonicalJson.ts`, `chain.ts`) passes them too.
- app: `KeystoreSigner` (StrongBox → TEE fallback, attestation challenge, retries without attestation if a device rejects it),
  `LedgerRepository` (Mutex + Room transaction, KEY_INIT at seq 0), `EntryWriter` (corrections are new entries),
  `TamperSimulator` (raw SQL, debug/demo only, Restore survives restarts), Home with the "+" manual keypad, Ledger (by day,
  entry detail with per-entry signature check, Void), Integrity (Verify chain, stats, simulator).
- Tests: core 24 ✅, web 14 ✅, assembleDebug ✅. Instrumented tests written (`TrustLayerInstrumentedTest`), not run yet: no device connected.
- Needs team: run `.\gradlew.bat :app:connectedDebugAndroidTest` with a phone attached.

## Phase 3 — Passport end-to-end
- core: `Passport` model (spec §11.1), `Aggregates` (integer metrics: median, nearest-rank p10, shares in basis points),
  `PassportBuilder` (blocked when the chain is broken), `PassportSigning` ("DD-PASSPORT-v1\n" domain), `QrCodec` (DD1 format,
  raw deflate, 64 KiB inflate cap), plus a first `PlausibilityEngine` (CHAIN_BROKEN, MANUAL_HEAVY, LOW_HISTORY; the rest come in phase 9).
- **Format decision:** `integrity.flags` lists only codes that fired (spec §11.1's example showed zero counts). With every code
  listed, the QR was 973 chars; now it is 805, inside the ≈700–900 target. The dashboard shows absent codes as 0 (✓).
  `shared/test-vectors/passport_sig.json` was generated this way, and Kotlin and TS both pass it.
- app: `TrustService`, `PassportService` (Keystore-signed), Passport screen (7/30/90-day period, trust score + flags, metrics,
  full-screen QR at ECC M with max brightness, "Copy as text" for the dashboard's paste box).
- web: `qrCodec.ts`, `verify.ts` (checklist steps 1–7, offline), `eligibility.ts` (labelled illustrative), `flags.ts`,
  Scan view (camera / upload / paste), Passport view (badges, metric cards, distribution stats, gauge, checks, eligibility, footer).
- Tests: core 28 ✅; web 23 ✅ (golden passport, altered payload, non-canonical, bad sig, foreign key, expired, garbage, eligibility).
- **Needs team (spec §21.5):** create the Firebase project (Spark, Firestore in asia-south1), `npm i -g firebase-tools`,
  `firebase login`, copy `.firebaserc.example` → `.firebaserc` with the project id, then
  `cd web; npm run build; cd ..; firebase deploy --only hosting,firestore`. After that, scan the phone QR from the hosted URL.

## Phase 4 — UPI
- core: `Signal` types (spec §7.9, `@Serializable` for demo scenarios, plus two non-signed extensions: `SpeechAmount.itemCode/customerName`
  and `SpeechItem`, which feed the `est` price-list rule), the complete `FusionEngine` state machine + spec §8.2 rules,
  `CommitPolicy`, `UpiParser` (generic + PhonePe/GPay/Paytm/BHIM wording, Marathi/Hindi keywords, ignores sent/paid/debited),
  `UpiDeduper` (same amount + package within 60 s), `Phrases` (mr/hi/en readback + "बरोबर?" prompts).
- **Rule-order decision (spec §8.2):** the UDHAAR and REPAID intent rules run *before* the UPI rows, because the REPAID row says
  "mode CASH unless UPI present", which is unreachable if UPI_ONLY runs first. A spoken amount that differs from the UPI
  credit lowers UPI_ONLY from 0.95 to 0.75. A UPI payer name is attached as a customer only for udhaar repayments.
- app: `SignalBus`, `CaptureCoordinator` (process-wide; one coroutine drives the engine with 250 ms ticks; pending commit with
  5 s undo + TTS readback, confirm card with voice YES/NO for 6 s, NO → manual edit sheet, unmatched log), `TtsSpeaker`
  (mr-IN → hi-IN → en-IN), `UpiNotificationListener` + `UpiIngest` (UPI ref HMAC-hashed with the device salt immediately),
  `UpiSimulator` (posts a real notification; if access is not granted it feeds the same text into the parser), Home live cards,
  notification-access prompt. `LlmClient`/`NoopLlmClient` and `PerfTracker` added as minimal versions (completed in phases 10/11).
- Tests: core UPI parser (10 cases) + dedupe + fusion UPI path ✅; assembleDebug ✅.
- Needs team: on a real phone, receive a small UPI payment in PhonePe/GPay/Paytm and check that the entry appears; adjust the package list
  (Settings) or the regexes if a wording differs (spec §21.4).

## Phase 5 — Speech
- core: `NumberWords` (hand-written mr/hi tables 0–100 with spelling variants, checked for completeness by a test; English words),
  `TextNorm` (Devanagari digits, nukta, chandrabindu, short/long vowels, ण/ळ/ऱ folding, applied to both tables and transcripts),
  `SpeechParser` (hundreds incl. fused Marathi "एकशेवीस"/"दीडशे", thousands, दीड/डेढ़/अडीच/ढाई, साडे/साढ़े/सव्वा/पावणे/पौने,
  digits with ₹/रु/rs, ranges → last number, quantities before किलो/ग्राम are skipped, keyword phrases are consumed so "लिख **दो**"
  is not read as 2, customer name from "Xला/Xना/X को/from X" with a stop list, price-list item, YES/NO only in short utterances).
- `core/src/test/resources/speech_cases.json`: 73 Marathi + 67 Hindi + 7 English utterances, all ✅ (147).
- app: `AsrEngine` (+ `NoopAsrEngine`), `SherpaAsrEngine` (NeMo-CTC or transducer layout, int8 preferred), `AudioPipeline`
  (AudioRecord 16 kHz VOICE_RECOGNITION → Silero VAD 0.3–8 s → ASR → parser → SignalBus; mic input ignored while TTS speaks;
  transcript only in local_notes), `CaptureService` (foreground, camera|microphone, "Pause" action), `ModelManager`
  (presence + SHA-256 from `tools/checksums.txt`, copied into assets by a Gradle task), Home capture controls,
  and a labelled demo tool "Type what was said", which runs the real parser on typed text.
- sherpa-onnx **2.0.4** AAR (Apache-2.0) in `android/app/libs/` (git-ignored, ~58 MB). `tools/fetch_models.ps1 -SherpaOnly` downloads it;
  Gradle stops with that instruction if it is missing. ABIs limited to arm64-v8a + x86_64.
- `tools/fetch_models.ps1`, `tools/push_models.ps1`, `ml/asr/README.md` written.
- **Needs team:** a sherpa-compatible Marathi ASR model (IndicConformer export, see `ml/asr/README.md`) in `models/asr/mr/`;
  then on a phone say "एकशे वीस झाले" and "शामला उधार पन्नास लिहून ठेव". Until then the speech path can be tested with the typed-utterance tool.

## Phase 6 — camera + scale
- core `vision/Vision.kt`: `Luma` (downscale), `MotionDetector` (running-average background, MAD), `MotionCalibrator`
  (idle mean + 4σ, min 6), `DHash` (64-bit scene hash, Hamming), `ScaleOcr` (picks the largest numeric token, O→0 / l→1
  fixes, kg→grams), `ScaleStabilizer` (±5 g for ≥3 frames over ≥600 ms → ScaleStable; zero held 1 s → ScaleZero). `VisionTest` ✅.
- app: `CameraHost` (CameraX ImageAnalysis 640×480 KEEP_ONLY_LATEST + ImageCapture, bound to the capture service lifecycle;
  1 fps idle, `detectorFps` when active; counter-ROI motion → MotionChange/SceneSnapshot; scale-ROI OCR at `ocrFps` → stabiliser
  → ScaleStable/ScaleZero; `FrameHook` list for Phase 8 note detection; back to idle after 3 s still + scale at zero).
  `TextOcr` → `MlKitTextOcr` (bundled, offline), `MlKitScaleReader` (grayscale, contrast stretch, ×2, retries inverted),
  `SevenSegScaleReader` (stub that returns null until `vision/sevenseg.tflite` exists; never invents a reading).
- `CalibrationScreen` (Settings → Set up the camera): live preview, drag to draw scale (blue) and cash-area (green) boxes,
  "Test: read the scale now", 4 s still-background measurement → motion threshold, save to DataStore.
  Onboarding will reuse it in Phase 14.
- Tests: `:core:test` ✅, `:app:testDebugUnitTest` ✅, `:app:assembleDebug` ✅.
- **Needs team (real device):** calibrate on the stall stand; check the scale is read within ~1 s of settling on the
  team's actual scale (LCD and LED); check the idle CPU use with the service running (target: 1 fps idle analysis).

## Phase 7 — full fusion
- `core/src/test/resources/fusion_scenarios.json`: **34 table-driven scenarios** (UPI only / summed / vs. spoken, change-giving,
  duplicate track, inconsistent notes, spoken-only → confirm or LLM, UPI intent without notification, self-correction,
  notes-only incl. weak detections → unmatched, weight-only with/without price list, ±35 % estimate penalty, udhaar with/without
  customer, repaid cash/UPI, UPI+cash with/without spoken total, second window after UPI grace, cancel, 15 s timeout,
  scale-zero + 3 s still, motion keeps window open, scene-hash evidence, YES/NO/motion open nothing).
  `FusionScenarioTest` runs them with a 250 ms tick and also checks the commit action and `cash + upi = amount`. All ✅.
- Fix: udhaar without a customer could reach 7580 bp and auto-commit; §8.2 says confirm. It is now capped at 7499 bp.
- App: "Check these" card on Live (unmatched windows; summary of what was seen/heard without names or transcripts; "Add as
  entry" opens the keypad prefilled with the rules' best guess and writes a MANUAL entry; "Not a sale" marks it resolved).
- Coordinator fixes: a second sale arriving during the 5 s undo window now commits the first one instead of dropping it;
  an unanswered confirm card replaced by a new one goes to "Check these".
- Tests: `:core:test` ✅, `:app:testDebugUnitTest` ✅, `:app:assembleDebug` ✅.
- **Needs team (real device):** a live multi-signal sale (scale + voice + note/UPI) with readback and undo.

## Phase 8 — notes + serials
- core `vision/Notes.kt`: `Box` (IoU, ROI→frame mapping), `NoteTracker` (IoU > 0.4, ≥3 hits over ≥400 ms → one
  `NoteSeen` per track, majority-vote denomination, 1 s expiry, close-up gesture: width ≥ 35 % and still 500 ms → once),
  `SerialText` (clean, position-aware O/0, I/1, S/5, B/8… fixes, `^[0-9][A-Z]{2}[0-9]{6}$`, adjacent-token join; needs
  at least one real letter so digit runs such as phone numbers are not accepted).
- core `plausibility/Replays.kt`: `ReplayDetector` recomputes replays from the **signed ledger** (incoming sales, a
  serialHash seen within 24 h, voided sales excluded). `PlausibilityEngine` adds `REPLAYED_NOTE` (−8 each, cap −40).
  `TrustService` passes them in. The app's `serial_seen` table is kept as the fast index for the live notice.
- Fusion: a later sighting of the same track can carry the serial hash (kept); a late serial for a track of a closed
  window is ignored instead of opening an empty window. 2 new scenarios (36 total).
- app: `NoteDetector` → `MediaPipeNoteDetector` (model from `models/vision/inr_notes.tflite`, IMAGE mode, score 0.6,
  max 6), `FakeNoteDetector` (**demo mode only**, labelled "Demo: simulated note detector", demo-panel buttons),
  `NoteDetectorProvider` (real model, else fake only in demo mode, else none), `SerialReader` (ImageCapture still →
  crop +10 % → ML Kit OCR, retries at 90°/270° → HMAC with device salt; raw serial never stored), `NoteHook`
  (FrameHook on active frames → tracker → SignalBus; close-up → serial → re-send with hash; on-screen notice when the
  hash was received in the last 24 h), `serial_seen` upsert in `EntryWriter`.
- `ml/currency/`: `train.py` (Model Maker, COCO or VOC, float + QAT int8 export), `labels.txt`, `requirements.txt`, README.
- Tests: `NotesTest` (14: IoU, tracker timing/votes/two notes/expiry/close-up, serial normalisation, replay window,
  void, REPLAYED_NOTE −8 and cap −40, late serial in fusion). `:core:test` ✅, `:app:testDebugUnitTest` ✅, `:app:assembleDebug` ✅.
- **Needs team:** (1) collect and label note photos, train on Linux/WSL/Colab, push `inr_notes.tflite` + `labels.txt`;
  (2) organisers: is pre-training allowed (spec §21); (3) real-device check with real notes: serial OCR under stall
  lighting, and confirm the number-panel pattern on current notes; (4) same note shown twice → REPLAYED_NOTE on the 2nd sale.

## Phase 9 — plausibility
- `PlausibilityEngine` now has every rule of spec §10:
  - **P0:** CHAIN_BROKEN, REPLAYED_NOTE, CLOCK_ROLLBACK, MANUAL_HEAVY, LOW_HISTORY.
  - **P1:** DUPLICATE_SCENE, BURST, STOCK_MISMATCH, PRE_LOAN_SPIKE.
  - **P2:** CASH_SHARE_SHIFT, OFF_HOURS.

  Integer maths throughout; flag details carry entry numbers and ratios only.
- Interpretations (simplest reading of the spec; recorded here):
  - BURST: the limit for a day is max(4, p99 of sales per active minute over the **14 days before that day**). The day itself is excluded so a burst cannot raise its own limit. Bursts do not overlap.
  - CLOCK_ROLLBACK: wall time < max time seen − 60 s, or a wall vs. monotonic mismatch > 2 min within one bootId. One flag, −15. ClockPoints come from every ledger row (`PlausibilityEngine.clockPoints`).
  - STOCK_MISMATCH: needs ≥7 distinct days with stock entries in the period.
  - DUPLICATE_SCENE: one flag (−10) when any day has ≥3 pairs at Hamming ≤5.
  - CASH_SHARE_SHIFT: needs ≥14 history days; σ floor of 2 percentage points.
  - OFF_HOURS: 5th–95th percentile ±30 min over the previous 28 days; needs ≥50 sales.
- Flags are computed on demand from the ledger (the Room `flags` table stays unused). Anyone holding the signed ledger can recompute them.
- UI: a shared `TrustCard` (score, band, flags grouped with plain-language titles, capped penalties). It is used on **Integrity** (last 30 days, refreshed by "Verify chain") and on **Passport**. The passport integrity block (flag counts) and the dashboard explanations already covered all codes.
- Tests: `PlausibilityTest` (16 cases, at least one per rule plus clean-history and low-history checks). `:core:test` ✅ (83), `:app:testDebugUnitTest` ✅, `:app:assembleDebug` ✅.
- **Needs team (real data):** DUPLICATE_SCENE uses the counter-ROI scene hash taken when motion stops. On a stall with an empty counter, many sales may look alike. Check the false-positive rate with a day of real captures before relying on it.

## Phase 10 — on-device LLM
- core `llm/ResolverProtocol.kt`:
  - Builds the resolver's user message: parsed amounts and intents only, with no names, serials or UPI refs. The transcript is added only when "use speech text for AI" is on.
  - Parses the answer strictly (`ignoreUnknownKeys=false`; JSON is extracted from prose or code fences).
  - Validates the answer: type NONE, unknown enums, an inconsistent type/mode, an **amount not supported by the signals**, udhaar without a customer, and MIXED without UPI are all rejected.
  - Caps LLM confidence at 9000 bp and sets `evidence.llmUsed`. This is an existing signed field, so the format is unchanged.

  `ResolverProtocolTest` (8) ✅.
- app:
  - `LiteRtLmClient` (LiteRT-LM 0.20.1; API checked with javap): lazy load, NPU → GPU → CPU, greedy sampling, 4 s timeout (a late answer is dropped), warm-up when the capture service starts, unload on memory trim. It reports UNAVAILABLE without `models/llm/gemma.litertlm`, so the app still runs without the model.
  - `LlmResolver`: strict JSON with one retry ("Return valid JSON only."); otherwise the confirm card is shown.
  - `Explainer`: passport explanation (≤80 words) and daily summary (≤40 words) in the vendor's language. The passport screen shows it labelled "written by the on-device AI".
  - Prompts are in `assets/prompts/` (resolver_system, passport_explainer, daily_summary).
- Build note: a KDoc containing a `/*` glob opens a nested Kotlin comment. KSP then reported the class as "could not be resolved".
- Tests: `:core:test` ✅, `:app:testDebugUnitTest` ✅, `:app:assembleDebug` ✅.
- **Needs team:**
  - Download a Gemma `.litertlm` (accept the Gemma terms), then run `tools\push_models.ps1`.
  - On the device, check which backend loads (NPU/GPU/CPU) and the latency.
  - Check the quality of the Marathi and Hindi explanations.
  - Daily summary at DAY_CLOSE is wired in Phase 14 with the day-close flow.

## Scope change (2026-12-15): simple record keeping
Requested by the team: the app is now a record-keeping tool only. Nothing about banks or loans.
- **Removed:** credit passport + QR, integrity screen, tamper simulator, hash chain + Keystore signing, trust/plausibility scoring, confidence display, serial-number replay, UPI notification capture, the web dashboard and the Firebase config (`web/`, `shared/`, `firebase.json`, `firestore.*`).
- **Added:**
  - First-run registration: shop name, owner, mobile, address, business type, owner photo (camera or gallery), finger signature, 4-digit PIN (PBKDF2, offline).
  - A mobile + PIN login on every start.
  - Home: shop header, a "Set up the camera" card until calibration is saved, live camera with Start/Stop, today's cash/udhaar totals, recent entries with a receipt button, and a + button for a manual entry.
  - Spoken item lists: "टोमॅटो चाळीस, कांदा साठ" becomes item lines and total = sum (`core/speech/Items.kt`, 8 tests). The lines are editable before saving.
  - PDF receipts: 80 mm, with shop details, items, qty, amounts, total, payment (cash/udhaar) and signature. They can be shared through any app or printed with Android Print.
  - Records tab: by day, with receipt and cancel. Udhaar tab: balance per customer. Settings: profile, camera setup, language, lock.
- **Database:** Room v2 with destructive migration. Old test data is wiped on upgrade.
- **Tests:** `:core:test :app:testDebugUnitTest :app:assembleDebug` all pass.
- **Needs the team:** a real-device check of registration, the live camera and the receipt share/print. Real voice still needs the speech model (`tools/push_models.ps1`). Until then, use the debug "type what was said" box.

## Clean home + capture page + validation (2026-12-15)
- Home: greeting ("Good Morning, <name>."), week strip, today tiles (cash, entries), one "Start capturing" card, quick actions. The shop name/photo header and the Recent list are gone.
- New Live capture page (route `capture`, no bottom bar). It starts the camera and mic on entry. The undo/confirm cards and "Check these" live here.
- Udhaar switched off for this phase: tab removed, entry sheet cash-only. A spoken udhaar goes to "Check these" (`CaptureCoordinator.UDHAAR_ENABLED = false`).
- Validation (`core/util/Validate.kt`, 6 tests):
  - names: 2–40 letters, Devanagari allowed;
  - mobile: 10 digits starting 6–9;
  - PIN: 4 digits, not 1111/1234/9876;
  - amount: ₹1–50,000, 2 decimals;
  - quantity: number with ≤3 decimals plus unit (kg, g, pc, dozen, L, ml) and per-unit maximums. Spoken "अर्धा किलो" pre-fills 0.5 kg.
- Registration/login redesign:
  - step header with progress bars;
  - errors under each field;
  - 4-box PIN entry;
  - login auto-submits on the 4th digit and locks for 30 s after 5 wrong tries.
