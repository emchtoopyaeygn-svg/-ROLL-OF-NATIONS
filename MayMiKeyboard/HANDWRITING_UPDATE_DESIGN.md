# MayMi Keyboard — Handwriting Model Update Design

Status: design specification only. No automatic update client is implemented by this document.

## Update policy

MayMi must distinguish three different update channels:

1. **Google ML Kit SDK / recognizer implementation**
   - This is an Android dependency shipped in the APK.
   - Updating the SDK version requires a new MayMi APK build and installation.
   - It must not be described as silently auto-updating inside the installed APK.

2. **Google ML Kit dynamically downloaded language models**
   - These are managed through `RemoteModelManager`.
   - The app must check availability and request downloads before recognition.
   - Google's installation-path guidance says dynamically downloaded models require app-managed download/update/deletion; do not assume that a previously downloaded model is automatically refreshed when Google publishes a new one.
   - The installed model must remain available for offline use.
   - The current implementation now calls `RemoteModelManager.download(model, ...)` whenever the handwriting panel requests a language model, including when it is already installed. Android's `RemoteModelManager` documentation states that this succeeds immediately when there is no update and attempts to download an updated version when one is available. This provides an automatic model-refresh check when the handwriting panel is opened; it is not a background periodic updater. Runtime availability and recognition quality of each exact language tag must still be verified on a real device.
   - Pali currently maps to the Myanmar (`my`) recognizer plus local Pali vocabulary ranking. It is not a dedicated Pali handwriting model.

3. **MayMi-owned custom recognition models (future channel)**
   - When MayMi has a legally redistributable custom ONNX/TFLite model, publish a signed version manifest and model files from a controlled HTTPS release endpoint.
   - Manifest fields: schema version, model ID, language/script, semantic model version, minimum app version, file size, SHA-256, HTTPS download URL, release notes, and signing-key ID/signature.
   - The app checks the manifest periodically when online and on explicit user request; use ETag/Last-Modified and exponential backoff.
   - Download to a temporary file, enforce size limits, verify SHA-256 and signature, validate model metadata/runtime compatibility, and run a small smoke inference before activation.
   - Activate atomically only after all checks pass. Keep the previous known-good model until the new model has passed validation and a successful recognition smoke test. If validation fails, discard the candidate and continue with the previous model.
   - Never download executable code or DEX/JAR/APK payloads through the model updater. Model-only updates must be data files.
   - No handwriting strokes, recognized text, or personal corrections are uploaded by default.

## Offline and rollback behavior

- Recognition must use the last successfully installed model while offline.
- Update checks must never block the keyboard from opening or typing.
- Failed or interrupted downloads must leave the active model untouched.
- Keep at least one previous known-good custom model where storage permits.
- If no compatible model exists, disable only handwriting recognition and leave normal keyboard layouts usable.

## Release / APK updates

Changes to Java/Kotlin code, the ML Kit dependency, model runtime, or manifest schema that requires new client logic must ship as a MayMi APK update. The app may notify the user and open the trusted release page; silent APK installation is not assumed or promised.

## Current implementation facts to verify

- The current branch contains a handwriting canvas and ML Kit Digital Ink integration.
- The current code requests language tags `my` and `en-US`; `fromLanguageTag()` returning a non-null identifier is necessary but not sufficient to prove useful Myanmar handwriting accuracy.
- Pali currently reuses the Myanmar recognizer and ranks candidates against a Pali word list; this is a fallback, not a dedicated Pali model.
- No custom MayMi model package, signed model manifest, or custom-model rollback manager is currently integrated. The Google-managed ML Kit model path keeps the existing recognizer active while an update is requested and continues using it if the update fails. No on-device Myanmar/Pali evaluation set is currently integrated.
- Do not claim automatic upstream model updates, Myanmar/Pali accuracy, APK success, or device verification until each is actually implemented and tested.

## Acceptance tests

1. No network: keyboard opens and uses the last known-good model; a failed update request must not disable it.
2. New valid manifest: update is detected and model downloads without blocking typing.
3. Corrupt file, wrong hash, invalid signature, oversized file, incompatible model: update is rejected and old model remains active.
4. Interrupted download: resume or retry safely; never replace active model with partial data.
5. Smoke inference fails: rollback to previous model.
6. App code/runtime update required: user is prompted to install a new MayMi APK; normal keyboard remains usable meanwhile.
7. Verify `my` and `en-US` model identifiers and recognition on the target Android device; do not infer language availability from generic language-code lists.
8. Pali acceptance requires its own Myanmar-script handwritten test set and reported CER/WER/top-3 accuracy. Lexicon ranking alone is not evidence of Pali handwriting support.
