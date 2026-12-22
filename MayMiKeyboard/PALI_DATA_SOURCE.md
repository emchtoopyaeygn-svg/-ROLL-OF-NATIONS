# Pali lexicon data source

MayMi Keyboard packages the following dataset as an offline Pali suggestion lexicon:

- Dataset: freococo/pali-words-myanmar-script
- File: pali-words-myanmar-script.jsonl
- Records: 220,252
- Format: JSON Lines; fields include word_id and pali_word
- License declared by dataset: CC0 1.0 Universal
- Source: https://huggingface.co/datasets/freococo/pali-words-myanmar-script
- SHA-256 verified by the build workflow: e80909eb8f8c1322ea2efc7335dbb03d3e74644d6df372b87c58f7428a6eccf9

The workflow downloads the dataset during the APK build, verifies the checksum, and places it in app/src/main/assets/pali_words.jsonl. The app uses it only for Pali prefix suggestions. It is not a Myanmar general spelling dictionary and is not used to automatically rewrite ordinary Myanmar text.


# Myanmar word-list data source

MayMi Keyboard also packages the JSON word lists from:

- Repository: https://github.com/myanmartools/myanmar-words
- Data: JSON lists for adjectives, adverbs, conjunctions, nouns, particles, postpositions, pronouns and verbs.
- License: MIT; the repository's LICENSE identifies Myanmar Linguistics team as copyright holder.
- Use in MayMi: offline candidate suggestions and vocabulary lookup only. These word lists are not an official spelling dictionary and are not treated as authoritative correction rules.

The separate URL https://github.com/emadshanab/WordLists-20111129 is a general web directory/file-name wordlist collection, not a Myanmar spelling resource, so it is not included.

# Kanaung Burmese word list (supplemental)

- Repository: https://github.com/kanaung/wordlists
- File: wordlists.list
- Source stated by its README: extracted and manually cleaned from the 2003 second-printing Myanmar Spelling Book.
- Repository license: WTFPL v2.
- Known limitations stated by the maintainers: the project was under construction; ordering errors and duplicate words may occur, and some characters required manual restoration.
- Use in MayMi: supplemental offline candidate vocabulary only. It is not represented as the latest official spelling edition and must not be used as the sole authority for automatic spelling correction.