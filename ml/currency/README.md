# Banknote detector (`inr_notes.tflite`)

MediaPipe Model Maker object detector (MobileNet-MultiHW-AVG, Apache-2.0), labels `10 20 50 100 200 500`
(Mahatma Gandhi New Series notes). **No Ultralytics / YOLO** (AGPL).

## Data
- Our own photos are preferred: each denomination, front and back, flat, folded, partly covered by a hand,
  on the stall counter, under daylight / tube light / evening lamp. Aim for ≥150 boxes per class.
- Label with any tool that exports COCO or Pascal VOC (e.g. Label Studio, CVAT). Category names must be the
  label strings exactly.
- A public dataset may be used only if its licence allows commercial reuse; record it in `THIRD_PARTY.md`.
  Whether pre-collected data is allowed before the build window is an open question for the organisers (spec §21).
- Do **not** commit images to git. Keep `data/` outside the repo or git-ignored.

```
data/train/images/*.jpg       data/train/labels.json        (COCO)
data/validation/images/*.jpg  data/validation/labels.json
```

## Train (Linux, WSL2 or Colab: Model Maker has no Windows wheels)
```bash
pip install -r requirements.txt
python train.py --data data --out out --epochs 40
```
Ship `out/inr_notes_int8.tflite` as `models/vision/inr_notes.tflite` with `labels.txt`, then
`tools\fetch_models.ps1 -PrintHashes` → paste the SHA-256 into `tools/checksums.txt` → `tools\push_models.ps1`.

## App behaviour
- With the model present: `MediaPipeNoteDetector` (IMAGE mode on the cash-area crop, score ≥ 0.6, max 6).
- Without it: no note detection in normal mode. In Demo mode only, `FakeNoteDetector` (labelled
  "Demo: simulated note detector" in the UI) can report a note; the serial OCR on the close-up is still real.
- Target: mAP50 ≥ 0.85 on the validation split, ≤ 40 ms per crop on the demo phone (check in the Perf HUD).
