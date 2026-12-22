# MayMi Keyboard — Handwriting Recognition Implementation Plan

## Goal
Add an optional handwriting input mode to the existing Android IME without removing or changing the current Myanmar/English key layouts. The mode is intended to support Myanmar, English, and Pali, work offline after installation, and return editable Unicode text with candidate alternatives.

## Current repository inspection (2026-12-22)
- The current IME is a Java `InputMethodService` in `app/src/main/java/com/maymi/keyboard/MayMiImeService.java`.
- The current keyboard has Myanmar and English layouts, a candidate strip, and a Pali word list loader.
- There is no handwriting canvas, stroke capture component, handwriting model, or ONNX/TFLite inference dependency in the current app.
- The existing build workflow downloads word lists and builds a debug APK; it does not train or package a handwriting model.
- Do not describe handwriting recognition as implemented until an actual model is integrated and device-tested.

## Proposed architecture
1. **IME handwriting surface** — optional mode opened from a dedicated control. Keep the normal keyboard available as a one-tap return path.
2. **Stroke capture** — capture ordered touch points (x, y, time, pointer/stroke boundaries), render a high-contrast ink trail, and provide clear, undo, erase, and insert controls.
3. **Recognition adapter** — a small Java interface that accepts a normalized handwriting image and/or stroke sequence and returns ranked Unicode candidates with confidence values.
4. **Language-aware decoding** — separate Myanmar, English, and Pali candidate vocabularies/decoders. Do not silently rewrite uncertain text.
5. **Unicode validation** — validate Myanmar code-point sequences, combining marks, and stacked consonants; keep ဥ (U+1025), ဉ (U+1009), and ဦ (U+1026) distinct.
6. **Offline inference** — package a suitably small, legally reusable ONNX or TensorFlow Lite model in the APK; no network request during recognition.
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
- **English**: select a small offline handwriting model with a clear redistribution license and Android-compatible runtime.
- **Myanmar**: prioritize line/word-level handwritten recognition trained or fine-tuned on human-written Myanmar samples. Synthetic printed OCR data alone is insufficient.
- **Pali**: begin with Myanmar-script Pali vocabulary and common conjunct coverage, then add genuinely handwritten Pali samples. Do not assume a Burmese model automatically handles all Pali clusters.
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
1. Inspect model artifacts, vocabulary/classes, preprocessing, and licenses for the candidate Myanmar handwriting models.
2. Select or train a recognizer that handles continuous handwriting, not just isolated characters or printed OCR.
3. Implement the handwriting canvas and stroke-normalization pipeline behind a separate IME mode.
4. Integrate the model adapter and language-specific candidate ranking.
5. Add automated Unicode and regression tests, then build and test on an Android device.

## Safety and scope
- Preserve the existing keyboard layouts and Pali features.
- Do not edit the separate Unity game project.
- No paid services or online recognition dependency.
- No user handwriting/text uploads by default.
- No claim of completed recognition until the model, APK build, and on-device tests are verified.
