# Rust Edition: the engine inside Plag

The Rust Edition's "Jogar" starts a Rust Minecraft client that is **inside Plag's own APK**; it does not open another app.

- Engine: **Torch Client** (https://github.com/torch-client/torch-client), licensed **AGPL-3.0-or-later**, pinned at commit
  `b0dccd008c7f7de7b391d7ef86b429a915ed865b`. It is built **unmodified** by `.github/workflows/rust-engine.yml` (same command
  and flags as its own `tools/build_android.sh`: `cargo rustc --lib --crate-type cdylib --profile android --target
  aarch64-linux-android --features mobile_ui,small_audio`, nightly-2026-11-17, NDK 27.1.12297006).
- The library `libtorch_client.so` (arm64-v8a only) is kept in the GitHub release `rust-engine`. The `Build APK` workflow
  downloads it into `ZalithLauncher/src/main/jniLibs/arm64-v8a/` before Gradle runs. Without it the APK builds as before and the
  Rust Edition says the engine is not in the APK yet. When the engine workflow ends it starts `Build CI` by itself.
- Java helpers the engine calls through JNI are copied unchanged from Torch Client's `android/java` into
  `ZalithLauncher/src/main/java/com/torchclient/game/` (same package name: the engine looks them up by name; ProGuard keeps them).
  `CrashReport.java` is not copied. They keep Torch Client's license (AGPL-3.0-or-later).
- Manifest: `android.app.NativeActivity` (own process `:rust`, `lib_name` = `torch_client`), `FilePicker`, `ConnectionService`,
  and the documents provider `${packageName}.documents`.
- Torch Client does not distribute Mojang's files: the engine downloads the Minecraft assets by itself on first launch.
- Versions the engine understands (its README): 26.3, 26.2, 26.1.1 and 1.21.11. It does **not** read Horizon's `.hmod` / `.hnmod`
  mods or the `horizon-*.txt` config files; those are kept in `plag-rust/horizon/game` (26.4.1) and `game-26.3`, laid out like
  Pojarush, for the Horizon engine.
- Needs Android 9 (API 28) or newer and an arm64 phone. Nothing of this has been run on a device yet: it is compiled by CI only.

Source of the engine: https://github.com/torch-client/torch-client/tree/b0dccd008c7f7de7b391d7ef86b429a915ed865b
