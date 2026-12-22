# MayMi Keyboard 0.4.0

Myanmar/English Android IME prototype. This version adopts a Frozen Zawgyi-Old-inspired key arrangement while emitting Unicode text.

## 0.4.0 changes
- Dark, high-contrast rounded keys with larger touch targets and key-press preview popups.
- Three compact Myanmar input rows inspired by the familiar legacy QWERTY mapping.
- A separate Myanmar alternate layer exposes remaining consonants, independent vowels and signs.
- Long-press alternatives for vowels, medials, tones and consonant groups.
- Dedicated Pali/stacker popup with common conjunct sequences.
- English QWERTY, symbols layer, language switch, shift, emoji quick insert, space, backspace and enter.
- Per-key Unicode commit to avoid replacing a composing region while Myanmar vowel signs are being entered.

## Important limitations
- This is a Frozen-style inspired layout, not a byte-for-byte clone of Frozen Keyboard's proprietary layout.
- The offline word list is a small starter list. It is NOT the complete official Myanmar spelling dictionary.
- The Ministry of Education / Department of Myanmar Nationalities' Languages' Myanmar Spelling (DMNL) app describes its source as the 2019 Myanmar literary dictionary / second-edition spelling material. The dictionary data has not yet been imported or independently verified in this project.
- Full dictionary-backed automatic correction, sentence-aware correction, and a production-grade predictive model are NOT implemented yet. Do not claim official spelling compliance until the source data is lawfully obtained, integrated, and tested.
- Pali quick insert covers common conjunct sequences; it is not a complete Pali/Sanskrit input engine.
- Needs device testing for vowel placement, long-press behavior, touch accuracy, and compatibility across apps on HyperOS.

## Build
GitHub Actions workflow: **Build MayMi Keyboard APK**. Download artifact **MayMiKeyboard-debug**.
