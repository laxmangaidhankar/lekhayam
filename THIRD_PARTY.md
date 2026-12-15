# Third-party software, models and data

Every library, model, dataset and certificate used by the project, with its licence and source.
Versions match `android/gradle/libs.versions.toml` and `web/package.json`.

## Android libraries
| Library | Version | Licence | Source |
|---|---|---|---|
| Android Gradle Plugin | 9.5.3 | Apache-2.0 | google() maven |
| Kotlin (KGP, stdlib) | 2.4.0 | Apache-2.0 | kotlinlang.org |
| KSP | 2.3.15 | Apache-2.0 | github.com/google/ksp |
| AndroidX Core, Activity, Lifecycle, Navigation, Room, DataStore, WorkManager, CameraX, Hilt-AndroidX | see catalog | Apache-2.0 | developer.android.com/jetpack |
| ML Kit Text Recognition v2 (bundled Latin model, `com.google.mlkit:text-recognition`) | 16.0.1 | ML Kit Terms of Service (free, on-device) | developers.google.com/ml-kit |
| Jetpack Compose (BOM 2026.12.00), Material 3 | BOM | Apache-2.0 | developer.android.com/jetpack/compose |
| Dagger Hilt | 2.61 | Apache-2.0 | github.com/google/dagger |
| kotlinx.serialization | 1.13.0 | Apache-2.0 | github.com/Kotlin/kotlinx.serialization |
| kotlinx.coroutines | 1.11.0 | Apache-2.0 | github.com/Kotlin/kotlinx.coroutines |
| MediaPipe Tasks Vision (ObjectDetector) | 1.4.0 | Apache-2.0 | ai.google.dev/edge/mediapipe |
| LiteRT-LM Android (`com.google.ai.edge.litertlm:litertlm-android`) | 0.20.1 | Apache-2.0 | github.com/google-ai-edge/LiteRT-LM |
| JUnit | 4.13.2 | EPL-1.0 | junit.org |

## Web libraries
| Library | Version | Licence |
|---|---|---|
| React, React DOM | 19.3.1 | MIT |
| Vite | 8.4.3 | MIT |
| @vitejs/plugin-react | 6.3.1 | MIT |
| Tailwind CSS, @tailwindcss/vite | 4.3.5 | MIT |
| TypeScript | 5.9.3 | Apache-2.0 |
| Vitest | 4.1.12 | MIT |
| @zxing/browser, @zxing/library | 0.2.1 / 0.23.0 | MIT / Apache-2.0 |
| @peculiar/x509 | 3.1.0 | MIT |
| asn1js | 4.1.0 | BSD-3-Clause |
| Firebase JS SDK | 13.5.1 | Apache-2.0 |

## Native / AAR
| Library | Version | Licence | Source |
|---|---|---|---|
| sherpa-onnx (Android AAR, includes ONNX Runtime) | 2.0.4 | Apache-2.0 (ONNX Runtime: MIT) | github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4 |

## Models (not bundled; pushed to the phone)
| Model | File | Licence | Source |
|---|---|---|---|
| Silero VAD | `asr/silero_vad.onnx` | MIT | github.com/snakers4/silero-vad via sherpa-onnx `asr-models` release |
| IndicConformer Marathi (AI4Bharat, `indicconformer_stt_mr_hybrid_ctc_rnnt_large`, CTC, int8) | `asr/mr/*` | MIT | huggingface.co/udyogmandir/indicconformer-sherpa-onnx (sherpa-onnx metadata on the OpenVoiceOS ONNX export) |
| IndicConformer Hindi (AI4Bharat, `indicconformer_stt_hi_hybrid_ctc_rnnt_large`, CTC, int8) | `asr/hi/*` | MIT | huggingface.co/udyogmandir/indicconformer-sherpa-onnx |
| Gemma E2B-class LLM (LiteRT-LM format) | `llm/gemma.litertlm` | Gemma Terms of Use (accept on the model page) | huggingface.co/litert-community |
| INR banknote detector (our training, MediaPipe Model Maker) | `vision/inr_notes.tflite` + `labels.txt` | ours; training data licence to be recorded here | `ml/currency/` |

## Training tools (not shipped)
| Tool | Version | Licence |
|---|---|---|
| MediaPipe Model Maker (`mediapipe-model-maker`) | 0.2.1.4 | Apache-2.0 |
