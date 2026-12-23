# HBoard (MayMi Keyboard)

Android keyboard prototype for Myanmar, English and Pali. The keyboard emits Unicode text and uses a dark, high-contrast layout.

## Retained features

- Myanmar and English keyboard layouts, symbols, language switching, emoji insertion and word suggestions.
- Myanmar spelling assistance and English autocorrection.
- Pali conjunct picker and Pali word suggestions.
- Handwriting input for Myanmar, English and Pali, with candidate selection and correction.
- Dark, light and Liquid Glass themes.

The compact toolbar contains two equally sized feature tabs — **ပါဠ်ဆင့်** and **လက်ရေး** — with Settings kept separately on the right.

## Removed features

Voice Typing, Myanglish transliteration, and all text/screen translation tools have been removed from the application. Their UI, service classes, assets, permissions and feature-specific dependencies are no longer part of the app.

## Dictionary limitations

- The bundled Pali lexicon supports prefix suggestions; it is not a complete Pali/Sanskrit input engine.
- Myanmar suggestions and spelling assistance still require broader dictionary coverage and further verification.
- Automated checks and device testing are required before treating any change as release-ready.

## App configuration

- Application ID: `com.htookeyboard`
- Version name: `25.10.1997`
- Project folder: `MayMiKeyboard/`

## Build policy

The APK workflow remains manual-only. Do not create or release an APK unless the user explicitly authorizes it. Source checks may run independently and must not package or upload an APK.
