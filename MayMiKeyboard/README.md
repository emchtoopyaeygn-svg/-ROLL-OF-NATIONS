# MayMi Keyboard 0.2.0

Android IME prototype for Myanmar and English.

## Added in 0.2.0
- Candidate strip with up to three local word suggestions.
- Starter vocabulary with Buddhist/Pali words and everyday Myanmar words.
- Quick insert buttons for ပါဠ်ဆင့်, ဓမ္မ, and ဗုဒ္ဓ.
- Basic composing-text and backspace handling.
- Offline-first behavior; no network permission is requested.

## Important limitations
- The vocabulary is a small hand-curated starter list, NOT the official Myanmar spelling dictionary.
- Suggestions are prefix matches, not a full predictive language model.
- Pali stack composition is currently supported through Unicode key entry and quick insertions, not a complete stack editor.
- Device testing is still needed, especially on Redmi/HyperOS and apps with different editor behaviors.

## Build
GitHub Actions workflow: **Build MayMi Keyboard APK**. Download artifact **MayMiKeyboard-debug**.
