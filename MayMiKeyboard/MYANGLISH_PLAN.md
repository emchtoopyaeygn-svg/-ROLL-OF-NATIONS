# MayMi Keyboard — Myanglish Phonetic Input Plan

Status: product and implementation specification. The Myanglish conversion engine and UI are not yet implemented.

## Goal

Let a user type Burmese words with Latin letters using familiar Myanglish-style pronunciation (for example, `nay kaung lar`) and enter natural Myanmar Unicode text (for example, `နေကောင်းလား`) without needing to know the Myanmar keyboard layout.

This is a separate input mode, not a replacement for the existing English QWERTY mode or direct Myanmar keyboard.

## User experience

- Add a clearly labeled `Myanglish` mode switch alongside Myanmar and English input.
- In Myanglish mode, Latin keys enter a phonetic buffer. Do not immediately commit ambiguous Latin fragments as English text.
- Show 3–4 Myanmar Unicode candidates while the user types.
- Rank candidates using pronunciation/transliteration rules, the bundled Myanmar word lists, common phrase vocabulary, and Pali vocabulary where appropriate.
- Tapping a candidate commits that Myanmar Unicode result. Space/enter may commit the best-ranked candidate when the user enables that behavior; otherwise preserve the candidate choice and make commitment predictable.
- Provide backspace, clear, and an easy way to switch back to direct Myanmar or English input.
- Keep the feature offline after installation. No keystrokes or personal text are uploaded.
- Never silently replace already committed text. Allow correction before commitment and ordinary editor undo/backspace after commitment where supported.

## Transliteration design

- Support common Myanglish spellings and alternate spellings, not just one rigid romanization.
- Normalize case and harmless repeated-letter variants while retaining enough information to rank pronunciation differences.
- Parse syllable and word boundaries; support both spaced input (`nay kaung lar`) and common unspaced input (`naykaunglar`) where confidence permits.
- Model Myanmar consonants, vowels, medials, finals, tones/diacritics, and common syllable patterns. Handle ambiguous roman letters with multiple candidates rather than guessing one irreversible spelling.
- Apply Myanmar Unicode ordering/normalization to generated output. In particular, preserve correct `ေ` ordering and do not introduce a leading stray joiner.
- Use word frequency and phrase context to rank homophones and spelling variants. A dictionary match is evidence for ranking, not proof that a word is correct in every context.
- Pali mode should be able to rank Pali vocabulary, but must not pretend that a general Myanmar romanization rule is a dedicated Pali transliteration standard.

## Candidate examples for acceptance testing

The following are starter examples, not a complete transliteration standard:
- `nay kaung lar` → `နေကောင်းလား`
- `mingalar par` → `မင်္ဂလာပါ`
- `kyay zuu tin par tal` → `ကျေးဇူးတင်ပါတယ်`
- `chit tal` → `ချစ်တယ်`

Test alternate spellings and ambiguous forms with 3–4 candidates. Verify both spaced and unspaced input, punctuation, backspace, mode switching, and mixed English/Myanmar text.

## Quality and safety requirements

- Build a curated Myanglish-to-Myanmar test corpus with native-speaker review before claiming high accuracy.
- Measure top-1 and top-3 word accuracy, plus phrase accuracy; publish known limitations.
- Prefer a deterministic offline transliteration engine with dictionary/context ranking. Do not rely on cloud speech recognition for typed Myanglish.
- Keep dictionary provenance and licenses recorded. The existing general Myanmar word lists and Pali lexicon can assist ranking, but they are not an official complete spelling authority.
- Do not claim official Myanmar spelling-book compliance unless the current official data has been lawfully obtained and verified.

## Implementation sequence

1. Add a dedicated Myanglish input state and visible mode control without changing the existing Myanmar/English layouts.
2. Implement a pure offline romanization parser that returns multiple Unicode candidates.
3. Normalize and validate generated Unicode, including vowels, medials, tone marks, kinzi, and stacked consonants.
4. Add candidate ranking using bundled lexicons and common phrases.
5. Add safe commit behavior, backspace, correction, and mode-switch tests.
6. Run automated test vectors and then native-speaker/device testing before shipping.

## Non-goals

- Do not interpret Myanglish typing as microphone speech recognition.
- Do not change the original ROLL OF NATIONS project or its rules.
- Do not remove the existing direct Myanmar, English, Pali, or handwriting features.
