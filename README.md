# 🦆 QuackBoard

A fast, smooth Android keyboard combining **Gboard's Material You design** with **Advanced Kurdish Keyboard's Sorani layout and gestures**, powered by a **Rust native core** (`quackboard_core`) and a zero-allocation hardware-accelerated Canvas UI.

## Features

- **Languages**: Strictly **Kurdish Sorani (`کوردی`)** and **English** only.
- **Exact Kurdish Sorani Alignment**: Full 10-key Advanced Kurdish Keyboard layout (`ق ڤ ف غ ع ھ ە ت ح خ`, `ش س ی ێ ل ڵ ا ن ج چ`, `ب ز ر ڕ د وو و ۆ ک گ`, `↔ ئ پ ژ م ؟ ، . ⌫`, plus `½` ZWNJ half-space and secondary Arabic/Sorani extra layer).
- **Gboard Material You Style**: Rounded key pills, subtle elevation, 4 themes (Gboard Dark, Gboard Light, AMOLED Black, Material Blue), 2-page Gboard Feature Menu (Emoji, One-handed, Text editing, Clipboard, Resize, Theme, Undo, Autofill toggle, Number row).
- **Gestures**:
  - Spacebar swipe left/right: Smooth cursor glide (Gboard) or instant language switch (Kurdish KB), configurable in Settings.
  - Spacebar swipe up / Globe long-press: Quick Cut / Copy / Paste / Select All / Cursor panel.
  - Backspace swipe left: Delete entire word.
  - Swipe up on any key: Insert secondary/superscript number or symbol.
  - Swipe down across keyboard: Hide keyboard.
  - Double-tap Shift: Caps Lock with indicator dot.
- **Tab Suggestions & Autofill Toggle**: Rust-powered prefix + typo-tolerant suggestions for Kurdish Sorani and English, with a live ON/OFF Autofill toggle right in the keyboard menu and Settings.
- **Smart Clipboard Retention**: Persistent 2-column Gboard-style clipboard with Pin/Delete/Manual Reset and configurable auto-reset rules:
  - **Manual reset only** (never auto-clears)
  - **On reboot** (`BOOT_COMPLETED` receiver + boot-time check in Rust)
  - **Every day**
  - **Every month**
  - **Every year**
- **Gboard-Style Emoji Picker**: Categorized tabs (Recents, Smileys, People, Animals, Food, Travel, Activities, Objects, Symbols, Flags) with live search bar.
- **Rust Native Core**: Written in Rust (`rust/quackboard_core`) and compiled for `arm64-v8a`, `armeabi-v7a`, and `x86_64` via `cargo-ndk`.

## GitHub Actions Releases

- **Release APK** (`.github/workflows/release.yml`): Run manually via *Actions → Release APK → Run workflow* (or push a `v*` tag) to build and publish a full GitHub Release `.apk`.
- **Beta Pre-Release APK** (`.github/workflows/beta-prerelease.yml`): Runs automatically on every commit to `main` and publishes a `beta-test` **Pre-Release** `.apk` for beta testing.
