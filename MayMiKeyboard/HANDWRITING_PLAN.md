# MayMi Keyboard — Handwriting Recognition Implementation Plan

## Goal
Provide an optional handwriting input mode for Myanmar, English, and Pali without removing or changing the existing keyboard layouts. The target behavior is editable Unicode output, multiple candidates, offline use after model download, and no automatic submission.

## Current implementation audit (2026-12-22)

The source already contains a first handwriting-input implementation; this is not merely a future plan:

- `HandwritingCanvasView.java` captures ordered touch strokes with timestamps, draws the ink trail, and supports undo and clear.
- `MayMiImeService.java` provides a separate handwriting panel, language selectors, recognition action, and up to four selectable candidates.
- Google ML Kit Digital Ink Recognition is declared in `app/build.gradle` and used through `RemoteModelManager`, `DigitalInkRecognizer`, and `Ink`.
- Myanmar uses the ML Kit `my` model tag; English uses `en-US`.
- Pali currently reuses the Myanmar (`my`) recognition model and ranks its returned candidates against the local Pali word list. This is a vocabulary-based ranking aid, **not a dedicated Pali handwriting model**.
- The code requests model download through ML Kit and keeps the previous recognizer active until a newly created recognizer is ready. If the download fails and the previous recognizer matches the selected model tag, the UI reports that it can continue with the previous model.
- This is not a MayMi-controlled signed model updater. The current source does not implement its own model manifest, cryptographic hash/signature verification, version pinning, staged model files, persistent last-known-good archive, or guaranteed rollback. Do not claim those protections.
- The source has not been physically tested on the target Redmi/HyperOS device. Automated source checks do not establish handwriting quality, model availability for every locale, or fully offline operation on that phone.
- The current implementation should therefore be described as an **integrated prototype**, not a production-verified handwriting system.

## Architecture and behavior

1. **IME handwriting surface** — optional mode opened from a dedicated control. Keep the normal keyboard available as a one-tap return path.
2. **Stroke capture** — capture ordered touch points (x, y, time, pointer/stroke boundaries), render a high-contrast ink trail, and provide clear, undo, and insert controls.
3. **Recognition adapter** — keep model-specific APIs behind a small adapter that accepts strokes and returns ranked Unicode candidates.
4. **Language-aware decoding** — separate Myanmar, English, and Pali candidate vocabularies/decoders. Do not silently rewrite uncertain text.
5. **Unicode validation** — validate Myanmar code-point sequences, combining marks, and stacked consonants; keep ဥ (U+1025), ဉ (U+1009), and ဦ (U+1026) distinct.
6. **Offline inference** — confirm that each selected model is present and recognition succeeds with connectivity disabled. Do not infer offline support merely from a download API call.
7. **Feedback loop** — let users choose/correct candidates. Only save opt-in, local corrections; do not upload handwriting or personal text.

## Dataset and model research

### Human-written Myanmar data
- **Burmese Handwritten Sentence Dataset (BHSD)**: 2,850 sentence images from 54 writers, CC BY 4.0. It is useful for writer-independent evaluation and fine-tuning experiments, but is a small corpus. The split must be by writer to avoid writer leakage.
  - https://huggingface.co/datasets/DatarrX/Burmese-Handwritten-Sentence-Dataset
  - Dataset documentation: https://docs.datarrx.org/datasets/vision/bhsd/
- **Burmese character dataset**: 13,269 images across 54 classes, derived from handwritten and air-written character datasets, CC BY-SA 4.0. This is isolated-character coverage, not sentence-level handwriting; verify upstream attribution and ShareAlike obligations before redistribution.
  - https://huggingface.co/datasets/aungthuhein-dev/burmese-character-dataset

### Burmese/Pali text images (not handwriting)
- **Burmese OCR 5M**: 5,104,476 rendered line images for Burmese/Pali, CC BY 4.0. These are rendered OCR line images, not naturally handwritten samples. They may help vocabulary/Unicode coverage or synthetic pretraining, but cannot by themselves establish handwriting accuracy.
  - https://huggingface.co/datasets/pndaza/burmese-ocr-5m

### Existing recognition projects reviewed
- **Learn Myanmar Script / aungthuhein-dev/myanmar-handwriting**: an educational ONNX handwritten-character demo. Its model card explicitly says it is not a production-grade, general handwriting recognizer and requires clean, centered writing. Do not adopt it as the final recognizer without inspecting the exact model files, class coverage, model license, and testing all required characters.
  - https://huggingface.co/aungthuhein-dev/myanmar-handwriting
  - https://github.com/aungthuhein2005/learn-myanmar-script
- **ksithu/myanmar-crnn-ocr**: a compact ONNX model for scanned/printed document line recognition, trained on synthetic and real scanned documents. It is not documented as a handwritten-input model; do not treat its OCR accuracy as handwriting accuracy.
  - https://huggingface.co/ksithu/myanmar-crnn-ocr
- **lawun330/burmese-char-online-hwr**: educational/research-only material whose stated terms prohibit commercial use. Do not integrate unless permission and project distribution terms are clarified.
  - https://huggingface.co/lawun330/burmese-char-online-hwr

## Language coverage strategy
- **English**: verify the selected offline handwriting model on-device, including cursive and print-like writing.
- **Myanmar**: prioritize line/word-level handwritten recognition trained or fine-tuned on human-written Myanmar samples. Synthetic printed OCR data alone is insufficient.
- **Pali**: the current prototype reuses the Myanmar model with Pali lexicon ranking. A dedicated Pali model or validated Pali-specific recognition data is still needed for stronger Pali support.
- Use a shared input canvas, but allow separate language modes and decoders.

## Acceptance tests before release
- Recognition measured on held-out writers, reporting character error rate (CER), word error rate (WER), and top-1/top-3 candidate accuracy.
- Include clean, fast, slow, large, small, joined, and separated handwriting.
- Explicit confusion tests: ဥ / ဉ / ဦ; ဋ / ဌ / ဍ / ဎ; သဝေထိုး placement; medials and tone marks; common Pali conjuncts such as က္က, ဋ္ဌ, ဒ္ဓ, ဗ္ဘ.
- Test English print-like and cursive handwriting separately.
- Confirm offline inference, model size, memory use, latency, and battery impact on the target Redmi Android device.
- Never auto-commit low-confidence recognition. Show 3–4 candidates and allow manual correction.
- Do not claim a target accuracy until it is measured on a held-out test set and then verified on-device.

## Immediate next engineering steps
1. Add automated tests for handwriting language selection, empty-stroke handling, candidate limits, and lifecycle changes.
2. Verify model identifiers and download behavior for Myanmar and English; test Pali ranking separately from recognition.
3. Add a genuine model-update integrity and rollback design only if the upstream provider exposes verifiable model versions/artifacts; otherwise keep updates provider-managed and document that limitation.
4. Implement Unicode regression tests for the required Myanmar and Pali character groups.
5. Run offline and device tests before calling the feature complete.

## Safety and scope
- Preserve the existing keyboard layouts and Pali features.
- Do not edit the separate Unity game project.
- No paid services or online recognition dependency during recognition.
- No user handwriting/text uploads by default.
- No claim of completed recognition until the model, APK build, and on-device tests are verified.
- APK creation remains prohibited until the user explicitly authorizes it.
