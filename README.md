# Indic Keyboard

Rust engine + Jetpack Compose keyboard (IME) for Android: Hinglish/Roman -> Devanagari, Hindi, Sanskrit, Vedic.

engine/        Rust crate `indic_engine` (transliteration, word candidates, learning, JNI bridge)
  src/translit.rs   Hinglish and Strict (ITRANS-like) modes, Vedic accents
  src/words.rs      built-in word list for candidates
  src/lib.rs        JNI entry points used by NativeEngine.kt
rust-engine/   older first version of the engine, kept for reference
app/           Android app (Compose): KeyboardService, KeyboardUi, Layouts, Theme, Panels, Settings, VoiceInput, Emoji
build_rust.sh  runs cargo test and builds the .so files into app/src/main/jniLibs (needs rustup targets + cargo-ndk)

Build: ./build_rust.sh, then open this folder in Android Studio and Run.

Ready APK: https://github.com/Dev-Shivraj-26/indickey/releases/latest — every push to main builds it in the cloud and updates this release.

web-demo/index.html   browser demo of the keyboard (open it in any browser; can be hosted with GitHub Pages)
push.sh               helper to push this folder to GitHub from Termux: sh push.sh <repo-url>
