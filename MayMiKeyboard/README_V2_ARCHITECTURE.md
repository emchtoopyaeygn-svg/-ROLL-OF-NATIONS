# MayMi Keyboard V2 — Kotlin rebuild

This document describes the new implementation track on `rebuild/maymi-v2`.
The existing implementation is retained while V2 is developed alongside it.

## Preserved app identity

- Application ID: `com.htookeyboard`
- Display name: `HBoard`
- Version name: `25.10.1997`
- Minimum Android version: Android 7.0 (API 24)

## Architecture direction

- Kotlin-first Android application code.
- Platform-independent input-engine contracts and model types.
- Android IME service and keyboard presentation as separate layers.
- Layout definitions are data-driven and supplied through a verified-layout catalog.
- Layout-specific Myanmar input engines: Unicode, Bagan, and သင်ပုန်းကြီး.
- Feature modules for voice typing, Myanglish, handwriting, Pali, translation,
  clipboard, emoji/sticker/GIF, AI writing, shortcuts, themes, and keycaps.

## Input-engine correctness rule

The Bagan and သင်ပုန်းကြီး layouts must not be implemented from guessed mappings.
Their key maps, ordering, stacking, medial, vowel, and final-consonant behavior
must be checked against reliable reference implementations and tested with
real Myanmar typing examples before those modes are exposed to users.

The layout catalog deliberately exposes only definitions supplied by a verified
provider. No guessed Bagan or သင်ပုန်းကြီး mapping is included.

The initial Unicode engine includes a code-point-safe composing buffer,
Myanmar block classification, two narrowly scoped adjacent-sign ordering
repairs, and conservative handling of a directly typed E vowel after a base
consonant. It is still not a complete Myanmar keyboard or a replacement for the
current IME. E-vowel input after medials/stacks, full syllable parsing,
grapheme-aware delete, verified key maps, and Bagan/သင်ပုန်းကြီး input sequences
remain unfinished.

## CI policy

The dedicated GitHub Actions workflow runs JVM/Android unit tests only. It does
not assemble, sign, publish, or upload an APK. The latest verified run passed
after the Android SDK setup step was corrected.

## Build policy

Source work and tests may proceed on this branch. APK packaging remains disabled
until the user explicitly authorizes an APK build.
