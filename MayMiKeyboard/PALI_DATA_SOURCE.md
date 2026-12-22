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
