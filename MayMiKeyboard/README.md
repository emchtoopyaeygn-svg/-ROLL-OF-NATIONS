# MayMi Keyboard 0.5.0

Myanmar/English Android IME prototype. This version adopts a Frozen Zawgyi-Old-inspired key arrangement while emitting Unicode text.

## 0.5.0 changes
- Downloads and verifies the CC0 Pali Myanmar-script lexicon during GitHub Actions builds, then packages it as an offline app asset.
- Loads the Pali word list in the background and uses sorted prefix lookup for up to three live suggestions.

## 0.4.0 changes
- Dark, high-contrast rounded keys with larger touch targets and key-press preview popups.
- Three compact Myanmar input rows inspired by the familiar legacy QWERTY mapping.
- A separate Myanmar alternate layer exposes remaining consonants, independent vowels and signs.
- Long-press alternatives for vowels, medials, tones and consonant groups.
- Dedicated Pali/stacker popup with common conjunct sequences.
- English QWERTY, symbols layer, language switch, shift, emoji quick insert, space, backspace and enter.
- Per-key Unicode commit to avoid replacing a composing region while Myanmar vowel signs are being entered.

## Voice typing prototype status
- The current source includes an explicit microphone action for Myanmar (`my-MM`) and English (`en-US`) using Android's SpeechRecognizer, with partial results and up to four selectable transcript candidates.
- Microphone access requires Android runtime permission and a separate in-app consent because the system recognition provider may send audio to remote servers. MayMi does not intentionally save microphone recordings. On Android 12+ it prefers the platform on-device recognizer when one is available and requests offline preference; locale-level on-device support still depends on the device provider.
- Burmese recognition availability and quality depend on the installed speech provider and must be checked on the target phone. No accuracy guarantee is made.
- Android/system providers manage their own speech models. A MayMi-controlled signed model download, version verification, staged activation, and rollback system is NOT implemented yet.
- GitHub Actions compile-only checks passed for the voice-recognition source, including Java and Android resource compilation; this task does not produce an APK. A follow-up lifecycle safeguard now stops voice capture whenever the keyboard is dismissed and is awaiting its own compile check. No physical-device testing has been performed. The APK workflow remains manual-only.

## Important limitations
- This is a Frozen-style inspired layout, not a byte-for-byte clone of Frozen Keyboard's proprietary layout.
- The offline Pali lexicon is the 220,252-entry CC0 dataset by freococo. It is used for Pali prefix suggestions only; it is NOT the official Myanmar spelling dictionary.
- Myanmar general-language suggestions still use a small built-in starter list and are not full official-dictionary correction.
- The Ministry of Education / Department of Myanmar Nationalities' Languages' Myanmar Spelling (DMNL) app describes its source as the 2019 Myanmar literary dictionary / second-edition spelling material. The dictionary data has not yet been imported or independently verified in this project.
- Full dictionary-backed automatic correction, sentence-aware correction, and a production-grade predictive model are NOT implemented yet. Do not claim official spelling compliance until the source data is lawfully obtained, integrated, and tested.
- Pali quick insert covers common conjunct sequences; it is not a complete Pali/Sanskrit input engine.
- Myanglish currently has a small offline prototype for a limited set of common phrases and Pali formulae. It supports explicit incoming interpretation (Myanmar text plus fixed English meanings) and outgoing Myanglish for exact known Myanmar phrases only. Compact no-space input uses ambiguity-aware segmentation and rejects unknown/ambiguous text rather than guessing. This is NOT general sentence understanding, a complete transliterator, a live online dictionary, or a broad conversational translator. The engine currently uses a small hard-coded sample map; the larger Myanglish corpus has not been imported.
- Needs device testing for vowel placement, long-press behavior, touch accuracy, and compatibility across apps on HyperOS.

## Build status
- No APK build has been run in this work session, and no verified APK artifact is available.
- The verified workflow currently present on the feature branch is **MayMi Keyboard Source Checks**; it runs unit tests, Java compilation, and Android lint only. It does not assemble or upload an APK.
- Do not start or add an APK build workflow unless the user explicitly authorizes it.

## Current feature-branch notes
- Offline dictionary lookups can be constrained to the exact language code (`my` or `pi`); the original overloads remain for backward compatibility.
- Compact Myanglish segmentation uses a bounded dynamic-programming search and rejects inputs with multiple distinct complete readings.
- Regression tests cover punctuation-separated phrases, preservation of original input, and empty input. GitHub Actions source-check run #1 completed successfully on commit `925ef9774f2bb6879c825b0e89fb712631baf633`: JUnit unit tests, Java compilation, and Android lint all passed. This verifies that commit only; later changes require a new run.
- No APK has been built or requested in this work session. The APK workflow must remain manual-only and must not be started without the user's explicit approval.
