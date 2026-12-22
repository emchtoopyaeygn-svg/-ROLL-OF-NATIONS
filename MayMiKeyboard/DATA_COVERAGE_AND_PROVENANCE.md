# MayMi Keyboard — Text Data Coverage and Provenance

Status: engineering inventory, not a claim of complete language coverage.

## Current verified implementation boundary
- The SQLite starter lexicon contains a small curated sample of everyday Myanmar/Myanglish phrase pairs and four Pali formulae.
- The current Myanglish engine remains a phrase/segment prototype. It is not a general sentence-understanding system, grammar engine, or comprehensive transliterator.
- The Pali rows are tagged separately as `pi`, but four formulae do not constitute a Pali dictionary, grammar, or full Tipitaka corpus.
- No complete authoritative Myanmar spelling dictionary is bundled. The official spelling source must be separately licensed/authorized and versioned before claiming compliance.
- Voice and handwriting models are separate from text lexicon coverage.

## Data governance rules
1. Every imported dataset must have a recorded upstream URL, immutable revision or release, retrieval date, exact license text/identifier, attribution requirements, transformations, and checksum.
2. A dataset with unclear provenance or license is quarantined and must not be redistributed in the app or online packages.
3. Do not label a hand-curated sample as CC0 unless the contributor has explicitly dedicated it to CC0.
4. Keep source records and licenses per dataset, not a single assumed license for the entire merged database.
5. Preserve original text and canonical Unicode separately from normalized search keys.
6. Distinguish transliteration, translation, spelling correction, and grammatical analysis. Never present one as another.
7. Ambiguous input must return ranked alternatives or an uncertainty message, not a fabricated confident interpretation.
8. User keystrokes, clipboard contents, messages, voice audio/transcripts, handwriting strokes, and correction history are not silently uploaded or stored.

## Required coverage tracks
### Myanmar
- Unicode canonical forms and normalization tests.
- Official spelling dictionary integration only after permission/licensing and edition verification.
- Common words, inflections, compounds, particles, colloquial forms, punctuation and segmentation.
- Separate dialect/colloquial variants from formal spelling.
### Myanglish
- Roman spelling variants mapped to canonical Myanmar Unicode.
- Word boundaries, unspaced text, abbreviations, code-switching, colloquial and regional variants.
- Sentence-level parallel examples with verified English meanings where available.
- Confidence calibration and top-3 candidate evaluation.
### Pali
- Myanmar-script Pali and Roman Pali kept as linked but distinct forms.
- Diacritics, niggahita, consonant clusters, stacked consonants, sandhi, morphology and inflection.
- Canonical source references and verified translations.
- A word list alone is not a Pali grammar or complete corpus.
### English
- Common vocabulary and phrase data, case/punctuation normalization, and Myanmar-English code-switch examples.
- Keep translation optional and separate from spelling/prediction.

## Dataset intake checklist
- [ ] Source and exact revision recorded
- [ ] License and attribution reviewed
- [ ] Redistribution and commercial-use permissions confirmed
- [ ] Unicode normalization and duplicate checks pass
- [ ] Language/script tags verified
- [ ] Source provenance retained for each imported batch
- [ ] Human-reviewed sample and regression tests added
- [ ] Package checksum and signed manifest verified before online update

## Release gates
Do not call text coverage complete. Do not claim official Myanmar spelling compliance, comprehensive Myanglish understanding, or full Pali support until datasets are legally usable, integrated, and measured against a documented test set. Keep APK builds disabled until the user explicitly authorizes them.
