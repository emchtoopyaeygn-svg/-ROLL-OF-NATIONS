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
- Layout-specific Myanmar input engines: Unicode, Bagan, and သင်ပုန်းကြီး.
- Feature modules for voice typing, Myanglish, handwriting, Pali, translation,
  clipboard, emoji/sticker/GIF, AI writing, shortcuts, themes, and keycaps.

## Input-engine correctness rule

The Bagan and သင်ပုန်းကြီး layouts must not be implemented from guessed mappings.
Their key maps, ordering, stacking, medial, vowel, and final-consonant behavior
must be checked against reliable reference implementations and tested with
real Myanmar typing examples before those modes are exposed to users.

The initial Unicode engine in this commit is only a composing-buffer foundation.
It is not yet a complete Myanmar keyboard or a replacement for the current IME.

## Build policy

Source work and tests may proceed on this branch. APK packaging remains disabled
until the user explicitly authorizes an APK build.
