# MayMi Keyboard 0.3.0

Android on-screen keyboard prototype for Myanmar and English.

## 0.3.0 changes
- Redesigned compact key surfaces, spacing, rounded corners and candidate strip.
- Added all 33 basic Myanmar consonants across four rows.
- Added vowel signs, medials, tones, virama/stacker and common Myanmar punctuation rows.
- Added English QWERTY and a symbols page.
- Added tap feedback and editor-aware enter action.
- Candidate strip now filters a larger offline starter word list while typing and offers common phrases when idle.

## Known limitations
- The included lexicon is a starter list, NOT the latest official Myanmar spelling dictionary.
- It does not yet provide reliable full automatic spelling correction or a full predictive language model.
- Pali stacking can be entered using the virama/stacker and Unicode signs; a guided Pali composition editor is not yet implemented.
- Emoji support is currently a quick insert, not a full emoji picker.
- Device testing is still required on Redmi/HyperOS and different apps.

## Build
GitHub Actions workflow: **Build MayMi Keyboard APK**. Download artifact **MayMiKeyboard-debug**.
