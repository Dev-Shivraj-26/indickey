#!/usr/bin/env bash
# One-time setup:  rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android
#                  cargo install cargo-ndk        (needs ANDROID_NDK_HOME set)
set -euo pipefail
cd "$(dirname "$0")/engine"
cargo test
cargo ndk -t arm64-v8a -t armeabi-v7a -t x86_64 -o ../app/src/main/jniLibs build --release
