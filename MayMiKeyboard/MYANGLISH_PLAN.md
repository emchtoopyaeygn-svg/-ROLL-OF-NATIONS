# MayMi Keyboard — Myanglish, Two-Way Chat, and Voice Typing Plan

Status: staged implementation in progress. The first explicit Share/Select chat helper is implemented, and the offline phrase engine now contains a reviewed starter set of Myanmar chat phrases plus common Three Refuges / homage Pali phrases, spelling variants, and conservative multi-line sentence composition. It remains a phrasebook-based prototype, not a general Myanglish transliterator, full-sentence translator, or dedicated Pali romanization engine. The Android SpeechRecognizer voice-typing path has passed GitHub Actions Java/resource compile-only checks, with explicit microphone action, runtime permission, online-processing consent, on-device recognition preference where supported, and up to four selectable transcript candidates. A subsequent safeguard stops microphone capture when the keyboard is dismissed and is awaiting compile verification. No physical-device test has been done; Burmese locale support depends on the installed recognition provider. The provider manages its own speech models; a MayMi-managed signed model updater with version verification and rollback is not implemented. Do not start an APK build until the user explicitly asks.

## 1. Optional mode selection

- Add a separate, clearly labeled Myanglish mode alongside existing Myanmar and English modes.
- The Myanglish chat helper only operates after the user explicitly selects Myanglish mode or invokes its translation action.
- Normal Myanmar/English typing remains unchanged. Never auto-switch modes or silently transform ordinary typing.
- Provide an obvious way to exit Myanglish mode and return to the previous mode.
- Voice typing is a separate, explicitly invoked microphone action; it must not activate merely because Myanglish mode is selected.

## 2. Myanglish input for Myanmar and Pali

- Accept Latin-letter phonetic input for Myanmar and Myanmar-script Pali.
- Support common spelling variations and both spaced input (e.g. `nay kaung lar`) and unspaced input (e.g. `naykaunglar`) where confidence permits.
- Show 3–4 candidate results; let the user choose before committing ambiguous text.
- Rank candidates with pronunciation/transliteration rules, bundled Myanmar vocabulary, phrase context, and Pali lexicon data.
- Include backspace, clear, correction, predictable space/enter behavior, and mixed-language input.
- Output valid Myanmar Unicode ordering. Preserve correct `ေ` ordering and do not introduce stray joiners.
- Pali support must include Myanmar-script Pali vocabulary, stacked consonants/conjuncts, diacritics and relevant spelling patterns. Pali candidates must be ranked with the available Pali lexicon. Do not claim a dedicated Pali romanization standard or high accuracy until a reviewed standard and test corpus exist.

## 3. Two-way Myanglish chat helper (opt-in)

### Incoming Myanglish → Myanmar / English / voice

When the user explicitly selects or shares an incoming message such as `nay kaung lar`, show:
- Original text exactly as received.
- Myanmar Unicode interpretation, e.g. `နေကောင်းလား`.
- English meaning, e.g. `How are you?`.
- Optional spoken reading of the Myanmar interpretation.
- Pronunciation guide where useful.

Keep transliteration and translation distinct. If the phrase is ambiguous or the translation is unavailable, show alternatives or clearly mark it as uncertain rather than inventing a meaning.

### Burmese or Pali reply → Myanglish

When the user writes a Burmese or Pali-script reply, offer a Latin-letter Myanglish rendering for review, editing, copying, or insertion into the current chat composer. Preserve the original Unicode text. Never send a message automatically.

### Access and privacy limits

- Do not silently read other apps' messages. Android IME APIs do not provide general access to incoming chat messages.
- Initially support explicit select/copy/share-to-MayMi actions for incoming text.
- Do not upload typed text, selected messages, or corrections by default.
- Any optional online translation or later accessibility integration must be separately explained, explicitly enabled, and permissioned.

## 4. Myanmar and English voice typing

- Provide an explicit microphone button that converts speech into editable text in the selected language: Myanmar or English. Add an optional mixed Myanmar-English mode if the chosen engine supports it reliably.
- Aim for the highest practical accuracy, including regional accents, vowel/consonant variation, hesitant or unclear speech, fast speech, and imperfect articulation. Never promise 100% accuracy.
- Use contextual language models and Myanmar/English vocabulary to rank plausible transcriptions. For uncertain words, show alternatives and let the user correct them rather than silently committing a low-confidence guess.
- Preserve the speaker's intended words; do not rewrite or translate speech unless the user explicitly chooses that action. Punctuation and sentence segmentation must be editable.
- Handle noise, pauses, microphone permission denial, network loss, and unsupported language/model states gracefully.
- Prefer on-device/offline recognition where Myanmar and English models are verified to work. The current prototype uses Android SpeechRecognizer after an explicit in-app consent and microphone permission; its provider may send audio to remote servers. The current code does not yet verify locale availability before starting, and Burmese support must be tested on the target phone. Do not upload or store recordings by default in MayMi.
- Test with consenting native speakers across regional accents, speaking speeds, ages, voice characteristics, code-switching, noisy/quiet environments, and clear/unclear articulation. Measure Myanmar and English word error rate and phrase accuracy separately.
- Keep raw audio and correction data local by default. Any future personalization from corrections must be opt-in and user-controllable.

## 5. Voice-model online update system (new requirement)

### Update policy

- Check for model metadata/manifest updates on a daily schedule when network is available, and also offer a manual "Check for updates" action.
- A daily check should normally download only a small signed manifest. Download large model files only when a newer compatible version exists, the user has enabled model downloads, and the configured network policy allows it.
- Show model name, version, file size, source, license, release notes, and download progress. Allow Wi-Fi-only downloads and a pause/cancel option.
- Keep the current known-good model available while downloading and validating a replacement. Do not interrupt active dictation.
- Activate a new model only after all checks pass and a smoke test succeeds. Keep at least one last-known-good version and roll back automatically if initialization or inference fails.
- Continue working offline with the last valid cached model. If no offline model is installed, explain that voice typing requires the selected online service or a model download.
- Model updates may contain model weights and non-executable configuration only. They must never deliver executable code, native libraries, scripts, or APKs through the model updater. Engine/SDK/runtime changes require a separately reviewed app/APK update and explicit user installation.
- Never silently install an APK or change the user's selected voice model without showing the update state and providing controls.

### Security and integrity

- For any MayMi-managed model package, use HTTPS and a signed manifest. Verify the manifest signature with a public key pinned in the app; verify each downloaded file's SHA-256 hash, expected size, model identity, version, supported languages, runtime compatibility, and license metadata before activation. Android SpeechRecognizer's provider-managed model downloads are outside this MayMi-controlled verification and rollback mechanism.
- Reject expired, unsigned, malformed, downgraded, incompatible, or hash-mismatched releases. Prevent rollback to a known-vulnerable version except through an explicit recovery path.
- Download to a staging directory, validate there, then atomically switch the active model pointer. Never overwrite the last-known-good files in place.
- Do not execute downloaded content. Keep model files isolated from app code and use least-privilege storage.
- Avoid sending audio, transcripts, or personal corrections to the model-update server. Update checks should send only the minimum app/model version and platform compatibility data needed.

### Candidate engine evaluation (not yet selected)

- Evaluate Google's ML Kit GenAI Speech Recognition API: current documentation describes Basic on-device recognition and an Advanced GenAI mode on select devices; it is beta and has device/runtime requirements. Confirm Burmese and English locale support on the actual target device before relying on it.
- Evaluate Nara SAR: its public model card describes Burmese/English offline CPU inference and an INT8 ONNX acoustic model, but the INT8 model is about 366 MB plus an approximately 84 MB language model; the supplied runner is completed-audio rather than streaming, and the card reports no independently held-out WER/CER benchmark. Treat it as a research candidate, not a proven phone-ready choice.
- Evaluate Raj 0.6B: its public model card describes Burmese-English code-switching and Apache-2.0 licensing, but performance, Android runtime conversion, memory use, latency, and phone compatibility must be independently tested before adoption.
- Compare candidate engines on the same consent-based test corpus: Myanmar-only, English-only, mixed speech, regional accents, unclear articulation, names/numbers, background noise, CPU/RAM/battery, latency, offline behavior, model size, license, and update mechanism.
- Do not bundle or download a large model until its Android compatibility, size, memory use, license, and real-device accuracy have been checked. The final engine may use separate Myanmar/English models or a mixed-language model if tests justify that choice.

## 6. Offline behavior and quality

- Prioritize offline transliteration/conversion and bundled vocabulary.
- Translation, speech recognition, and text-to-speech availability may depend on locally available language data; clearly show when an offline result is unavailable.
- Build native-speaker-reviewed test sets for Myanmar and Pali, including alternate Myanglish spellings, ambiguous phrases, stacked consonants, diacritics, and spaced/unspaced typing.
- Build separate consent-based speech test sets for Myanmar and English. Evaluate accents and imperfect articulation, not only studio-clean speech.
- Measure top-1/top-3 candidate accuracy, phrase accuracy, speech word error rate, latency, and resource use before making quality claims.
- Keep data-source provenance and licenses documented. Existing wordlists and Pali lexicon assist ranking but are not proof of official spelling compliance.

## 7. Implementation sequence — no APK build yet

1. Finalize user experience, explicit mode selection, and privacy behavior.
2. Define Myanglish-to-Myanmar and Myanglish-to-Pali rules and test corpus.
3. Implement offline candidate generation and ranking.
4. Implement Burmese/Pali-to-Myanglish output with user review.
5. Implement explicit incoming-text translation panel, English meaning, and optional speech where supported.
6. Evaluate Myanmar/English speech engines and models for accent coverage, offline capability, licensing, Android compatibility, and performance.
7. Implement editable voice typing and uncertainty candidates.
8. Implement signed-manifest model updater, daily metadata checks, staged downloads, integrity checks, atomic activation, and rollback.
9. Test privacy boundaries, Unicode correctness, Pali conjuncts/diacritics, speech recognition across speakers, model update failure/recovery, and real-device usability.
10. Only after the user explicitly authorizes it, prepare and build an APK.

## Non-goals

- Do not modify the ROLL OF NATIONS game.
- Do not alter existing Myanmar, English, Pali, or handwriting behavior.
- Do not process messages unless the user explicitly invokes the Myanglish feature.
- Do not activate the microphone without a user action.
- Do not claim 100% speech accuracy.
- Do not start or publish an APK build without the user's explicit instruction.
