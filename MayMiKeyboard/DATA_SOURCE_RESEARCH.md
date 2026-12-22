# MayMi Keyboard — Text Data Source Research

Research snapshot: 2026-12-22
Purpose: identify candidate sources and define safe intake gates. This is not a claim that these datasets have already been imported, independently audited, or fully validated.

## Executive decision
Build a source-separated data pipeline, not one untraceable merged wordlist. Keep each upstream dataset as its own source batch with exact revision, license, attribution, checksum, retrieval date, transformation log, and validation status. Only promote approved batches into offline packages. Online data must use the same signed-manifest and rollback protections described in HYBRID_DATABASE_DESIGN.md.

## Candidate sources

### 1. Myanmar words — MIT candidate
- Source: https://github.com/myanmartools/myanmar-words
- Repository describes Myanmar word lists grouped by parts of speech in text and JSON formats and states MIT licensing.
- Intended use: initial general vocabulary/POS seed and candidate suggestions.
- Limits: not an official spelling authority; no guarantee that every item is current, complete, or spelling-book approved.
- Intake: record exact commit and LICENSE file; inspect individual word files; NFC normalize; deduplicate; sample manual review; retain POS/source provenance.
- Status: candidate for import after exact revision/license capture.

### 2. Myanmar NLP written corpus — large CC0 candidate
- Source: https://huggingface.co/datasets/freococo/myanmar-written-corpus
- Dataset card states CC0 1.0 and reports 10,675,505 rows / about 1.51 GB. It warns the text is not fully clean and cites aggregation from public sources.
- Intended use: offline/online corpus-derived frequency, phrase and spelling-candidate statistics after filtering; NOT a direct spelling authority.
- Limits: too large to ship wholesale in a phone keyboard; noisy text can reinforce errors; CC0 claim and upstream source provenance should be checked per snapshot.
- Intake: sample and audit; remove duplicates, boilerplate, malformed Unicode and sensitive/private text; extract frequency counts and short reviewed phrase candidates only; never include full corpus in APK.
- Status: research/frequency source only pending snapshot and provenance audit.

### 3. Myanglish parallel corpus — useful baseline, narrow style
- Source: https://huggingface.co/datasets/DatarrX/myX-myanmar-to-myanglish-corpus
- Dataset card states CC BY-SA 4.0, 2,121 human-curated pairs, columns for Myanmar Unicode, Myanglish and an official-standard romanized field.
- Important limitations explicitly stated by the publisher: no standardized Myanglish orthography; spellings vary by person, region and phonetic habits; this release is predominantly one author's style; it does not cover all internet slang and does not include English semantic translations or chat abbreviations.
- Intended use: a baseline parallel set for transliteration and variant discovery, not a complete Myanglish decoder.
- License implications: attribution required and derivative database distribution must comply with ShareAlike terms. Keep this batch isolated and confirm compatibility before merging with differently licensed data.
- Status: candidate for experimental use after legal compatibility review; recruit multiple consenting native contributors to add variation.

### 4. Pali Myanmar-script word index — CC0 candidate
- Source: https://huggingface.co/datasets/freococo/pali-words-myanmar-script
- Dataset card states CC0 1.0, 220,252 unique Myanmar-script Pali headwords, JSONL about 14.7 MB, derived from pndaza Tipitaka Pali-Burmese dictionary extraction.
- Intended use: Pali lexical lookup, stacked-consonant/Unicode coverage, spelling candidates and index building.
- Limits: headword index only; does not by itself provide Roman Pali, meanings, inflections, grammar, sandhi, verified usage context or complete canonical forms.
- Intake: verify upstream snapshot and license; check Myanmar Unicode sequences, duplicates, malformed entries and headword quality; add Roman forms and grammar only from separately licensed/verified sources.
- Status: strong compact candidate for offline Pali lookup after validation.

### 5. Pali–Myanmar dictionary corpus — MIT candidate, large
- Source: https://huggingface.co/datasets/DatarrX/pali-myanmar-dictionary-corpus
- Dataset card states MIT, 306,063 entries, about 184 MB; fields include word, part of speech, etymology and Myanmar definition; derived from pndaza/tipitaka-pali and curated by DatarrX.
- Intended use: Pali definitions, POS and etymology lookup; candidate for a compressed offline subset and fuller online dataset.
- Limits: dataset card's MIT declaration and upstream rights should be reconciled with original source terms; generated instruction/response fields are not necessarily independent human-verified definitions. Review entries, grammar labels and provenance.
- Status: candidate, not automatically approved; verify upstream license and attribution chain before distribution.

### 6. Pali Tipitaka parallel text — non-commercial restriction
- Source: https://huggingface.co/datasets/freococo/tipitaka_pali_in_15_scripts
- Dataset card says source is Vipassana Research Institute / Tipitaka.org, and source files are made freely available for non-commercial use with attribution; dataset is labeled CC BY-NC 4.0.
- Intended use: research/evaluation and Pali–Myanmar alignment only if project use remains within the non-commercial permission.
- Limits: do not include in commercial or unrestricted redistributed product without additional permission. A mirror's license cannot override upstream restrictions.
- Status: research-only until written permission clarifies app redistribution and use.

### 7. Pali Vinaya parallel corpus — CC0 candidate
- Source: https://huggingface.co/datasets/freococo/vinaya-pitaka-pali-myanmar-parallel
- Dataset card states CC0 1.0, 3,335 aligned paragraph rows, sourced from pndaza digitized texts and associated with the Chaṭṭha Saṅgāyana tradition.
- Intended use: Pali–Myanmar alignment, phrase lookup and evaluation.
- Limits: covers Vinaya Pitaka only, not all Tipitaka; alignment and text accuracy still need sampling.
- Status: candidate after source/revision and content checks.

### 8. Myanmar–English–Pali dictionary — custom license, hold
- Source: https://huggingface.co/datasets/freococo/myanmar-english-pali-dictionary
- Dataset card shows 71.4k rows with Myanmar headword, English meaning and Pali meaning, but license is listed as custom.
- Intended use: potentially useful multilingual lookup.
- Limits: custom license terms must be read and permission clarified; no import based solely on dataset card.
- Status: quarantined pending explicit license review.

### 9. Myanmar POS / sentence corpora — non-commercial only
- myPOS: https://github.com/ye-kyaw-thu/myPOS — 11,000 sentences, manually segmented/POS tagged; CC BY-NC-SA 4.0.
- mySentence: https://github.com/ye-kyaw-thu/mySentence — 47,127 sentences and 8,465 paragraphs; CC BY-NC-SA 4.0.
- Intended use: research/evaluation or non-commercial development if compatible with terms.
- Limits: non-commercial and ShareAlike restrictions; cannot silently merge into a differently licensed commercial package.
- Status: research-only until product distribution terms are confirmed.

### 10. Myanmar tokenization tools — code, not a lexicon
- myWord: https://github.com/ye-kyaw-thu/myWord — syllable, word, sub-word and phrase segmentation; repository describes MIT-licensed unigram/bigram dictionaries.
- BurmeseNLP: https://github.com/aungthuhein2005/burmesenlp — rule-based normalization, Zawgyi/Unicode conversion, segmentation, POS, phrase chunking and lexicon tools; Python 3.9+ and PyYAML dependency.
- sylbreak: https://github.com/ye-kyaw-thu/sylbreak — Unicode syllable segmentation rules.
- Intended use: algorithm references and possible port/reimplementation after code license and compatibility review.
- Limits: Python packages are not directly drop-in Android Java code; test behavior and license exact code separately.
- Status: engineering references; do not bundle Python runtime by default.

### 11. Burmese romanization research set — narrow task
- Source: https://huggingface.co/datasets/SEACrowd/burmese_romanize
- Dataset card reports 2,335 Burmese names with Romanization/grapheme alignment; CC BY-NC-SA 4.0.
- Intended use: name romanization evaluation only.
- Limits: names are not everyday Myanglish chat; non-commercial ShareAlike terms.
- Status: research-only and not a general Myanglish training set.

## Official Myanmar spelling dictionary
No verified, legally redistributable complete official Myanmar spelling dictionary source has been established in this research pass. The project must not claim official spelling compliance or silently scrape/redistribute a published spelling book. Continue the existing permission request to the relevant Ministry/department; record exact edition, publication details, permitted digital use, redistribution rights, and update policy before integration. Until then, use clearly labeled supplementary wordlists and conservative suggestions only.

## Data model requirements
Each lexical record should support:
- stable internal ID; language/script; canonical Unicode text; normalized lookup key;
- alternative spellings and romanizations as separate rows with variant type and region/register if known;
- meanings by language, sense ID, usage example, POS, morphology/inflection, pronunciation/IPA/audio reference where licensed;
- source dataset ID, source record ID, upstream revision, license, attribution, confidence, reviewer status;
- status flags: raw, normalized, reviewed, approved, deprecated, disputed.

Never overwrite canonical spelling with colloquial spelling. Never treat formal transliteration as Myanglish pronunciation. Keep Pali Roman and Myanmar-script forms linked but distinct. Preserve multiple meanings and ambiguity.

## Collection plan
1. Snapshot and audit the MIT Myanmar wordlist and CC0 Pali headword index first.
2. Evaluate the 2,121-pair Myanglish baseline with its CC BY-SA 4.0 obligations; collect additional opt-in multi-author variants to reduce single-author bias.
3. Evaluate the MIT Pali dictionary after tracing upstream license and sampling definitions/POS/etymology.
4. Extract only carefully filtered frequency/phrase statistics from large Myanmar corpora; do not ship raw multi-GB corpora.
5. Obtain written permission for official Myanmar spelling book and any non-commercial Tipitaka sources before product redistribution.
6. Build held-out tests by language, script, register and task; measure top-1/top-3 accuracy, false corrections, Unicode correctness, latency, storage and offline behavior.
7. Only then build compressed offline SQLite packages and signed online update bundles. Do not send user text to online services by default.

## Important product scope
- Myanmar spelling suggestions, predictive typing and Myanglish transliteration are separate functions.
- Pali spellcheck, Pali dictionary lookup, morphology and translation are separate functions.
- English translation is optional and must not be confused with transliteration.
- Sentence understanding requires aligned multi-author sentence data and context evaluation; word lists alone cannot deliver it.
- Voice/handwriting recognition datasets and models are separate from this text-data inventory.
- APK build remains disabled until the user explicitly authorizes it.


### 12. Burmese romanization corpora — Apache 2.0, name-only release
- Source: https://github.com/ye-kyaw-thu/myRoman
- Repository states Apache License 2.0. Its currently described released corpus is `person-name (version 1.0)`; the sentence corpus is explicitly still being prepared and is not released.
- Intended use: evaluate name romanization only; not general chat Myanglish.
- Status: eligible for separate name-only evaluation after snapshotting the exact files and license. Do not represent it as a sentence database.

### 13. Mya2Rom — romanization engine, not Myanglish chat data
- Source: https://github.com/myanmaropenwordnet/mya2rom
- Repository provides JavaScript conversion into IPA, MLCTS, modified MLCTS and two simplified systems; repository identifies CC BY-SA 4.0 licensing and credits Wikipedia/Wiktionary-derived material.
- Important limitations documented upstream: stacked letters are not converted; asat forms, schwa/voicing changes, alternative pronunciations, Pali/Sanskrit-derived words and some named edge cases can fail.
- Intended use: algorithm research and comparative evaluation only. It is a formal romanization engine, not the colloquial Myanglish style users type in chats.
- License: any copied/adapted code or derived work must be reviewed for CC BY-SA compatibility and attribution. Do not paste its code into the app's differently licensed codebase without that review.
- Status: reference only; do not bundle as-is.

### 14. Spoken-style and code-mixed Myanmar corpora — supplemental, not Myanglish
- Myanmar Spoken Corpus: https://huggingface.co/datasets/freococo/myanmar_spoken_corpus — dataset card reports about 16 million spoken-style sentences, CC BY 4.0, and notes the text is not fully clean. Useful for conversational phrase-frequency research after source/provenance review; it is Myanmar-script spoken text, not romanized Myanglish.
- Burmese-English Code-Mixed Corpus: https://huggingface.co/datasets/DatarrX/Burmese-English-Code-Mixed-Corpus — dataset card reports 1,111 manually curated Unicode/English mixed sentences and Apache 2.0. Useful for mixed-script/English-token handling, not Myanglish transliteration.
- Myanmar Written-Spoken Text Pairs: https://huggingface.co/datasets/DatarrX/Myanmar-Written-Spoken-Parallel-Corpus — dataset card reports CC BY 4.0 and a small written/spoken parallel set. Useful for register variation; not romanization.
- Status: candidate research sources; snapshot exact files, inspect upstream provenance, and test before importing.

## Myanglish online-source conclusion (2026-12-22)
A public, general-purpose live Myanglish lookup API or comprehensive maintained online dictionary was not verified in this search. The strongest directly relevant online dataset located is DatarrX's 2,121-row parallel corpus on Hugging Face. It is downloadable data, not a documented live inference/API service. Its publisher says it is predominantly one author's style and does not cover all slang or abbreviations. Mya2Rom and myRoman are formal romanization/name resources, not substitutes for broad everyday Myanglish.

The raw dataset file was identified in the Hugging Face file browser, but the available retrieval path in this work session did not provide a verified complete byte-for-byte download. Therefore **no partial preview has been copied into the app database and no import is claimed**. Next safe ingestion step: retrieve the exact full `data.csv` snapshot, validate CSV row count/schema and Unicode, record commit `e6887bd` (dataset file) and the dataset-card revision, include the CC BY-SA 4.0 attribution/license in the separate dataset package, then run row-level QA. Keep it as a separately licensed source package rather than silently merging it into the general lexicon. Before distributing the combined APK, review the ShareAlike implications for the database/package as a whole.

## Online database implementation boundary
A Hugging Face-hosted dataset is an online source, not a guaranteed low-latency public query endpoint. Do not call it on every keystroke or upload typed text. Preferred architecture remains: periodic download of a signed, versioned data bundle; verify signature/hash; stage and validate; atomically activate; retain last-known-good; rollback on failure; keep the keyboard fully usable offline. Until a trusted host/API, update cadence, source permission and signed-manifest key are configured, describe online data as a planned update channel—not an already working online database.


### 15. Myanmar orthography correction pairs — CC BY-SA 4.0, narrow coverage
- Source: https://huggingface.co/datasets/DatarrX/myX-myanmar-orthography-corpus
- Dataset viewer reports about 4.8k rows and fields `noisy_sentence`, `correct_sentence`, `error_category`, and `target_words`; license is CC BY-SA 4.0.
- Useful task: evaluate sentence-level correction candidate ranking and detect known noisy-to-target patterns.
- Critical quality warning from visible samples: many preview rows repeatedly target the same spelling contrast (for example, the `ယောင်္ကျား` → `ယောကျာ်း` correction), with near-template sentences. The viewer shows only two error-category classes. Do not infer broad Myanmar orthographic coverage from the 4.8k row count.
- Status: candidate for a separately licensed, narrow evaluation/training batch only after full-file sampling, duplicate/template analysis, independent spelling verification and ShareAlike review. Not an official spelling dictionary and not a substitute for Ministry spelling authority.

### 16. myX-Mega-Corpus — Apache 2.0 dataset-card declaration, noisy large corpus
- Source: https://huggingface.co/datasets/DatarrX/myX-Mega-Corpus
- Dataset viewer reports about 18.5 million rows and Apache-2.0 license.
- Visible samples include mixed registers, Pali-script/roman content, malformed or inconsistent spacing, old/news text, URLs, ads/spam-like lines, and mixed Burmese/English. The card/viewer preview is not enough to establish source-by-source provenance or quality.
- Intended use: candidate for offline/online language-model frequency research only after upstream provenance review, Pali/English separation, spam/boilerplate removal, Unicode validation, privacy/sensitive-text filtering and deduplication. Do not ship the raw corpus in the keyboard.
- Status: research candidate; no direct ingestion approved yet.

## Additional source selection and import gate update
- Orthography correction pairs and Myanglish transliteration pairs are separate tasks and must remain separate data tables/packages.
- CC BY-SA 4.0 data cannot be treated as unrestricted public-domain material. Preserve author/publisher attribution and license notices, and obtain a compatibility review before combining or redistributing a derived database with other differently licensed data.
- Dataset viewer previews are not a verified full snapshot. No row is to be imported from preview snippets alone.
- For any import, capture exact immutable dataset revision, file paths, byte size, SHA-256, row count, schema, license text, attribution, upstream source lineage and QA report. Store the batch separately until review passes.
- Do not use the myX-Mega-Corpus or other large scraped corpora as an automatic spelling-correction authority. They may contribute frequency ranking only after cleaning and must never silently override a vetted canonical spelling.

### Additional license consistency check (2026-12-22)
- The myX Myanglish dataset card itself declares **CC BY-SA 4.0** and describes 2,121 rows as predominantly one author's typing style. This dataset-specific declaration is the one to follow for that dataset; do not replace it with a broader organization-level default license statement.
- DatarrX's general terms page describes CC BY 4.0 as the default for many datasets but explicitly says project-specific datasets may carry different terms and instructs users to check each repository's README/LICENSE. Therefore the general terms page does not override this corpus's CC BY-SA 4.0 declaration.
- Before shipping any derivative database/model, preserve attribution and review ShareAlike compatibility for the app's distribution model. Until that review is complete, keep the corpus as a research/evaluation source and do not bundle its rows into the app.
- The corpus card states 2,121 rows and 477 kB at the time checked; this is metadata only, not evidence that a complete immutable snapshot has been downloaded, hashed, schema-validated, or tested locally.
