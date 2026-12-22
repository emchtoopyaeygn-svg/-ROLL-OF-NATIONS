# MayMi Keyboard — Myanglish, Two-Way Chat, and Voice Typing Plan

Status: requirements/specification only. The Myanglish engine, chat helper, voice typing engine, and UI are not implemented yet. Do not start an APK build until the user explicitly asks.

## 1. Optional mode selection

- Add a separate, clearly labeled Myanglish mode alongside the existing Myanmar and English modes.
- The Myanglish chat helper only operates after the user explicitly selects Myanglish mode or invokes its translation action.
- Normal Myanmar/English typing remains unchanged. Never auto-switch modes or silently transform ordinary typing.
- Provide an obvious way to exit Myanglish mode and return to the previous keyboard mode.
- Voice typing is a separate, explicitly invoked microphone action; it must not activate merely because Myanglish mode is selected.

## 2. Myanglish input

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
- Optional spoken reading of the Myanmar result.
- Pronunciation guide where useful.

Keep transliteration and translation distinct. If the phrase is ambiguous or the translation is unavailable, show alternatives or clearly mark it as uncertain rather than inventing a meaning.

### Burmese or Pali reply → Myanglish

When the user writes a Burmese or Pali-script reply, offer a Latin-letter Myanglish rendering for review, editing, copying, or insertion into the current chat composer. Preserve the original Unicode text. Never send a message automatically.

### Access and privacy limits

- Do not silently read other apps' messages. Android keyboard APIs do not provide general access to incoming chat messages.
- Initially support explicit select/copy/share-to-MayMi actions for incoming text.
- Do not upload typed text, selected messages, or corrections by default.
- Any optional online translation or later accessibility integration must be separately explained, explicitly enabled, and permissioned.

## 4. Myanmar and English voice typing (new requirement)

- Provide an explicit microphone button that converts speech into editable text in the currently selected language: Myanmar or English. Include a clear language selector and an optional mixed Myanmar-English mode if feasible.
- Aim for the highest practical accuracy, including regional accents, vowel/consonant variation, hesitant or unclear speech, fast speech, and imperfect articulation. Do not promise 100% accuracy: speech recognition cannot guarantee perfect transcription for every speaker, recording condition, or phrase.
- Use contextual language models and Myanmar/English vocabulary to rank plausible transcriptions. For uncertain words, show alternatives and let the user correct them rather than silently committing a low-confidence guess.
- Preserve the speaker's intended words; do not rewrite or translate speech unless the user explicitly chooses that action. Punctuation and sentence segmentation should be editable.
- Handle background noise, pauses, microphone permission denial, network loss, and unsupported language/model states gracefully.
- Prefer on-device/offline recognition where reliable Myanmar and English models are available. If an online recognizer is needed for better coverage, disclose when audio leaves the device, ask for explicit opt-in, and do not upload/store recordings by default.
- Do not claim full offline support or Myanmar accent coverage until the exact models, licenses, device behavior, and test results have been verified.
- Test with consenting native speakers across multiple Myanmar regional accents, speaking speeds, ages, voice characteristics, code-switching, noisy/quiet environments, and clear/unclear articulation. Measure word error rate and phrase accuracy separately for Myanmar and English, and publish limitations.
- Keep raw audio and correction data local by default. Any future learning/personalization from corrections must be opt-in and user-controllable.

## 5. Offline behavior and quality

- Prioritize an offline transliteration/conversion engine and bundled vocabulary.
- Translation, speech recognition, and text-to-speech availability may depend on locally available language data; clearly show when an offline result is unavailable rather than pretending all features work offline.
- Build native-speaker-reviewed test sets for Myanmar and Pali, including alternate Myanglish spellings, ambiguous phrases, stacked consonants, diacritics, and both spaced/unspaced typing.
- Build separate consent-based speech test sets for Myanmar and English. Evaluate accents and imperfect articulation, not only studio-clean speech.
- Measure top-1/top-3 candidate accuracy, phrase accuracy, and speech word error rate before making quality claims.
- Keep data-source provenance and licenses documented. Existing wordlists and Pali lexicon assist ranking but are not proof of official spelling compliance.

## 6. Implementation sequence (no APK build yet)

1. Finalize the user experience, explicit mode selection, and privacy behavior.
2. Define Myanglish-to-Myanmar and Myanglish-to-Pali romanization rules and test corpus.
3. Implement offline candidate generation and ranking.
4. Implement Burmese/Pali-to-Myanglish output with user review.
5. Implement explicit incoming-text translation panel, English meaning, and optional speech where supported.
6. Evaluate available Myanmar and English speech recognition engines/models for accent coverage, offline capability, licensing, and Android compatibility before choosing one.
7. Implement voice typing with editable transcripts and uncertainty candidates.
8. Test privacy boundaries, Unicode correctness, Pali conjuncts/diacritics, speech recognition across speakers, and real-device usability.
9. Only after the user explicitly authorizes it, prepare and build an APK.

## Non-goals

- Do not modify the ROLL OF NATIONS game.
- Do not alter existing Myanmar, English, Pali, or handwriting behavior.
- Do not process messages unless the user explicitly invokes the Myanglish feature.
- Do not activate the microphone without a user action.
- Do not start or publish an APK build without the user's explicit instruction.
