# MayMi Keyboard — Offline + Online Hybrid Language Database

Status: architecture specification only. The app does not yet have a production online dictionary endpoint, remote synchronization client, signed data-package verifier, or automatic database update pipeline. Do not describe the hybrid database as implemented until these parts are built and tested. No APK build is authorized.

## Goals

- Keep everyday Myanmar, English, Myanglish, and Pali lookup usable without internet.
- Expand vocabulary, phrase coverage, meanings, romanization variants, and pronunciation metadata when the user is online.
- Let users explicitly request online lookup for unknown or uncertain input.
- Promote reviewed, compatible data packages into the local database so later use works offline.
- Never silently upload typed text, chat messages, handwriting strokes, voice recordings, or corrections.

## Architecture

### 1. Local offline store

Use an app-private SQLite database (Room may be adopted if the current Android/Gradle baseline supports it without a disruptive migration). Bundle a small seed database with the app. Store later verified data packages in app-private storage and import them transactionally.

Suggested logical entities:

- `entry`: stable entry ID, script/language, canonical text, entry type (word, phrase, Pali form, name, abbreviation), normalized lookup key.
- `form`: entry ID, written/romanized variant, normalization profile, spacing style, pronunciation variant, source and confidence.
- `meaning`: entry ID, language of meaning, concise definition, usage note, ambiguity label.
- `pronunciation`: entry ID, dialect/region label where verified, phonetic notation/audio reference if licensed, source and review status.
- `relation`: synonyms, inflections, phrase components, Pali lemma/form relationships.
- `provenance`: source name, source URL, version/date, license, attribution, reviewer status, checksum.
- `package_state`: active package version, schema version, last successful sync, last-known-good package.

All entries must preserve Unicode code points and Myanmar logical ordering. Do not normalize away meaningful Pali diacritics, niggahita, virama/stacked consonants, or distinctions such as ဥ / ဉ / ဦ. Keep Zawgyi conversion/normalization separate from canonical Unicode text.

### 2. Lookup order

1. Exact local canonical/variant match.
2. Local normalized and phonetic-variant lookup.
3. Local phrase segmentation and context ranking.
4. If online is enabled and available, query the remote dictionary service for additional candidates.
5. Show the source and confidence for remote results. Do not silently commit uncertain results.
6. Offer the user a save/update action; only reviewed, license-cleared, validated records may enter the durable offline dictionary.

If offline, skip steps 4–5 and use the cached local database.

### 3. Online service and data packages

A production endpoint still needs to be selected and provisioned. The current private game/keyboard repository must not be used as an unauthenticated public data endpoint; do not embed a GitHub personal access token, API secret, or other credential in the APK.

Preferred delivery pattern:

- A small public manifest describes package version, schema compatibility, supported language/domain, file size, SHA-256, release notes, source/license inventory, and package URL.
- The manifest is signed with a release key. The app pins the verification public key.
- Data packages are versioned, immutable, compressed, and contain data only (no executable code, scripts, native libraries, or APKs).
- Support full packages initially; add delta packages only after full-package integrity and rollback behavior are proven.
- A backend may provide online search for fresh results; a static package host can provide periodic offline database updates. These are separate functions and can be introduced in stages.
- Hosting choice, domain, operational ownership, and cost must be approved before implementation. A free-tier host may have quotas, availability limits, and terms that need checking.

### 4. Safe update procedure

1. Check connectivity and user update preferences.
2. Fetch only the small manifest; do not send typed text or message content.
3. Verify signature, version, expiry, schema compatibility, supported language tags, and downgrade policy.
4. Download only if a newer compatible package exists and the user's network policy permits it (Wi-Fi-only option).
5. Verify exact size and SHA-256 before opening the package.
6. Validate archive paths, record schema, Unicode validity, duplicate IDs, source/license fields, and maximum package size.
7. Import into a staging database/transaction; run integrity and lookup smoke tests.
8. Atomically activate the new database only after all checks pass.
9. Retain the previous known-good database and automatically roll back if activation or smoke tests fail.
10. Continue using the last valid local database when offline or when any update step fails.

Show update version, download size, sources/licenses, progress, and failure reason. Provide manual check, Wi-Fi-only, pause/cancel, and disable-auto-update controls. Avoid interrupting active typing.

### 5. Privacy

- Local lookup is the default and works without network access.
- Do not upload keystrokes, selected chat messages, clipboard contents, handwriting strokes, voice audio, transcripts, or correction history.
- Online lookup should be user-invoked and send only the query text necessary for that specific request; explain this before first use and provide a disable control.
- Do not retain query logs on the server unless a separate, explicit opt-in is introduced.
- Do not automatically send a message or insert an online suggestion without the user's action.
- No credentials or private signing keys may be embedded in the app.

### 6. Data quality and source policy

Each dataset must be checked for provenance, license, redistribution/derivative rights, language/script coverage, update date, and data quality before inclusion. Do not assume that a public GitHub/Hugging Face dataset is free for every use merely because it can be downloaded.

Candidate source roles:

- Myanmar general wordlists: supplementary lookup and candidate generation only; not authoritative proof of official spelling.
- Official Myanmar spelling dictionary: use only after the current edition and permission/redistribution conditions are verified. Never claim official compliance without the licensed, complete, reviewed dataset.
- Pali Myanmar-script lexicon: useful for candidate ranking and vocabulary coverage, but does not replace Pali morphology, grammar, sandhi, or a reviewed romanization standard.
- Myanglish: build a reviewed parallel corpus of roman spellings, pronunciation variants, canonical Myanmar Unicode, and verified English meanings. A generic Myanmar wordlist cannot provide this mapping by itself.
- Pronunciation: label dialect/region only when supported by source or native-speaker review. Do not invent regional labels.
- Every imported record must retain source and license metadata; unresolved-license data stays out of distributable packages.

### 7. Suggested release channels

- Stable: native-speaker-reviewed and license-cleared entries only.
- Candidate: optional experimental entries, visibly marked as unreviewed and excluded from automatic correction by default.
- User corrections: stored locally as personal suggestions; not uploaded or promoted to shared data without explicit opt-in and review.

### 8. Evaluation before release

- Offline tests with network disabled: lookup, candidate ranking, phrase segmentation, Pali forms, and database recovery.
- Online tests: endpoint failure, slow network, duplicate package, expired/invalid signature, hash mismatch, incompatible schema, interrupted download, insufficient storage, rollback.
- Quality tests: top-1/top-3 accuracy, false correction rate, ambiguity handling, Myanmar Unicode ordering, Pali diacritics/conjuncts, spaced/unspaced Myanglish, verified English meanings.
- Privacy tests: confirm no text/audio/message content is sent during background update checks.
- Real-device tests on the supported Android version and low-storage/network conditions.

## Implementation sequence

1. Freeze this data contract and verify source/license inventory.
2. Implement the local SQLite schema and seed importer; keep the existing phrase engine working as fallback.
3. Create a curated sample dataset and offline lookup tests.
4. Choose and provision a public package host plus optional online search service; do not assume the private repository can serve as a public endpoint.
5. Implement signed manifest and data-only package verification.
6. Implement staged import, atomic activation, last-known-good retention, and rollback.
7. Add user controls and optional online query flow.
8. Run automated security, privacy, correctness, and offline tests.
9. Only after explicit user authorization, build an APK.

## Current implementation boundary

The current Myanglish phrase engine is a small hard-coded offline phrase prototype. The Pali phrases in it are a starter set. It is not yet backed by a complete local database and it has no online database. This document describes the intended architecture, not completed functionality.
