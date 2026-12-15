# ASR models (sherpa-onnx)

The app loads an offline recogniser from `files/models/asr/<mr|hi>/` on the phone:

| Layout | Files | Config used |
|---|---|---|
| NeMo CTC (e.g. AI4Bharat IndicConformer) | `model.int8.onnx` (or `model.onnx`) + `tokens.txt` | `OfflineNemoEncDecCtcModelConfig` |
| Transducer | `encoder*.onnx`, `decoder*.onnx`, `joiner*.onnx` + `tokens.txt` | `OfflineTransducerModelConfig` |

Plus `files/models/asr/silero_vad.onnx` (MIT), which `tools/fetch_models.ps1` downloads automatically.

## Ready-made packs (used now)
`tools\fetch_models.ps1` downloads Marathi and Hindi from huggingface.co/udyogmandir/indicconformer-sherpa-onnx
(AI4Bharat IndicConformer large, CTC, int8, MIT) and checks the SHA-256 pinned in `tools/checksums.txt`.
Then `tools\push_models.ps1` copies them to the phone. The steps below are only needed to build your own export.

## Marathi (default)
AI4Bharat IndicConformer Marathi (MIT). It needs a sherpa-onnx compatible ONNX export of the CTC head:
1. Check the sherpa-onnx pre-trained model list (`asr-models` release) for a ready Indic/Marathi NeMo CTC pack first.
2. Otherwise, export with NeMo (`model.export("model.onnx")`, CTC decoder), add sherpa metadata with
   sherpa-onnx's `scripts/nemo/` helpers, quantise to int8 (`onnxruntime.quantization.quantize_dynamic`),
   and write `tokens.txt` from the model vocabulary.
3. Put the files in `models/asr/mr/`, run `tools\push_models.ps1`, then pin hashes with `tools\fetch_models.ps1 -PrintHashes`.

## Hindi (optional)
Any sherpa-onnx Hindi pack in one of the two layouts (e.g. a NeMo Hindi CTC or a Whisper-small-hi export) goes in `models/asr/hi/`.
Pick it in Settings → Speech language.

Licences must be recorded in `THIRD_PARTY.md`.
