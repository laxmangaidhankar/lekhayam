"""Train the INR banknote detector (spec §7.4) with MediaPipe Model Maker (Apache-2.0).

Usage (Linux / WSL2 / Colab):
    pip install -r requirements.txt
    python train.py --data data --out out --epochs 40

`data/train` and `data/validation` are COCO folders (images/ + labels.json) or Pascal VOC folders
(images/ + Annotations/). Category names must be exactly the labels in labels.txt ("10" … "500").
Output: out/inr_notes.tflite (float) and out/inr_notes_int8.tflite (QAT int8, the one we ship) + labels.txt.
"""
import argparse
import os
import shutil

from mediapipe_model_maker import object_detector


def load(folder: str, cache: str):
    if os.path.exists(os.path.join(folder, "labels.json")):
        return object_detector.Dataset.from_coco_folder(folder, cache_dir=cache)
    return object_detector.Dataset.from_pascal_voc_folder(folder, cache_dir=cache)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--data", default="data")
    ap.add_argument("--out", default="out")
    ap.add_argument("--epochs", type=int, default=40)
    ap.add_argument("--batch", type=int, default=8)
    ap.add_argument("--qat-epochs", type=int, default=10)
    a = ap.parse_args()

    train = load(os.path.join(a.data, "train"), os.path.join(a.out, "cache_train"))
    val = load(os.path.join(a.data, "validation"), os.path.join(a.out, "cache_val"))
    print("train:", train.size, "validation:", val.size, "labels:", train.label_names)
    expected = [l.strip() for l in open(os.path.join(os.path.dirname(__file__), "labels.txt")) if l.strip()]
    assert sorted(train.label_names, key=int) == expected, f"labels must be {expected}"

    options = object_detector.ObjectDetectorOptions(
        supported_model=object_detector.SupportedModels.MOBILENET_MULTI_AVG,
        hparams=object_detector.HParams(export_dir=a.out, epochs=a.epochs, batch_size=a.batch, learning_rate=0.3),
    )
    model = object_detector.ObjectDetector.create(train_data=train, validation_data=val, options=options)
    loss, coco = model.evaluate(val, batch_size=4)
    print("float  loss", loss, "mAP", coco.get("AP"), "AP50", coco.get("AP50"))
    model.export_model("inr_notes.tflite")

    qat = object_detector.QATHParams(learning_rate=0.3, batch_size=4, epochs=a.qat_epochs, decay_steps=6, decay_rate=0.96)
    model.quantization_aware_training(train, val, qat_hparams=qat)
    loss, coco = model.evaluate(val, batch_size=4)
    print("int8   loss", loss, "mAP", coco.get("AP"), "AP50", coco.get("AP50"))
    model.export_model("inr_notes_int8.tflite")
    shutil.copy(os.path.join(os.path.dirname(__file__), "labels.txt"), os.path.join(a.out, "labels.txt"))
    print("ship:", os.path.join(a.out, "inr_notes_int8.tflite"), "→ models/vision/inr_notes.tflite")


if __name__ == "__main__":
    main()
