<p align="center"><img src="better_type.svg" width="128" alt="Better Type icon"></p>

# Better Type

An Android system spell checker that runs [LanguageTool](https://languagetool.org) 6.8 entirely on your device.
Grammar and spelling checks in every text field, no server, no network.

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="270" alt="Better Type's editor explaining a grammar error and suggesting a fix">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="270" alt="Better Type underlining spelling and grammar errors in a messaging app">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="270" alt="Better Type settings">
</p>

## Features

- Spelling and grammar checking via Android's spell checker service, so it works in any app
- Runs fully offline, nothing leaves the device
- English and Russian
- Choose which languages to load; the text's language is detected automatically
- Keeps loaded languages in memory for fast checks

## Setup

Install the app, then go to Settings → System → Keyboard → Spell checker and choose Better Type.

## Changes to LanguageTool

The LanguageTool 6.8 sources in `lt/` are imported unmodified, except for:

- `lang-en`: `spelling_correction_model.bin` removed. A trained XGBoost model that upstream LanguageTool once used to re-rank spelling suggestions. Nothing in LanguageTool 6.8 loads it anymore (no `SuggestionsRanker` implementation, no XGBoost dependency), and it cannot be rebuilt from source.
- `core` tests: the prebuilt Lucene index `yy/ngram-index/` and `LuceneSingleIndexLanguageModelTest`, the only test that read it, removed for the same reason.
- `core`: the few uses of Guava's `Suppliers` (`Rule`, `RuleMatch`, `GenericUnpairedBracketsRule`, `CompoundAwareHunspellRule`) replaced with `java.util.function.Supplier` and a small `MemoizedSupplier` helper, so the app can use Guava's Android flavor. Guava's JRE flavor calls `VarHandle` in `AbstractFutureState`, which ART rejects with `VerifyError` on Android 12.
- `core` and `morfologik-speller`: Android 12 (API 31) compatibility fixes — `Scanner(InputStream, Charset)` changed to the `String` charset constructor, `Path.of` to `Paths.get`, and `ByteBuffer`/`CharBuffer` receivers cast to `Buffer` for covariant `clear`/`flip`/`position`, which are missing on Android 12. Java 16+ library APIs such as `Stream.toList()` are backported with core library desugaring.

## License

GPL-3.0-or-later. Bundled third-party components are listed in [NOTICE.md](NOTICE.md).
