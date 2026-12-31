# Rust Edition: the engine inside Plag

The Rust Edition's "Jogar" starts a Rust Minecraft client that is **inside Plag's own APK**; it does not open another app.

- Engine: **Horizon Android** (https://github.com/Vasysik/horizon-android), tag `v0.7.8`, commit
  `68a2c4dd1b9a9e511ad3758a79ab772b6f9e5b29`, licensed **MIT** ("Copyright (c) 2026 Ludovic Marie and the Horizon contributors").
  It is a Rust rewrite of Minecraft Java **26.3**. It has its own launcher: Microsoft, Ely.by and offline accounts, and it downloads
  the original game resources from Mojang on the phone (the APK holds no Mojang files, only generated engine tables).
- Later tags (v0.9.1 and newer, and the Pojarush/Starling engine that has 26.4.1) are under the PolyForm Shield licence with the
  Sunrise/Starling Additional Terms, which do not allow free-only restrictions to be broken (no paid features in forks); they are
  **not** used.
- `.github/workflows/rust-engine.yml` builds it with the same steps as that tag's own CI: `tools/android_prepare.py` and
  `tools/android_build.py --abi arm64-v8a --public --profile release` (Rust 1.95.0, NDK 28.2.13676358, JDK 25, Gradle 8.14).
  From the resulting APK only `lib/arm64-v8a/libhorizon_android.so` and `assets/*` (`engine-data.zip`, `LICENSE.txt`,
  `THIRD_PARTY_NOTICES.md`) are kept, as `horizon-engine.tar` in the GitHub release `rust-engine`.
- The `Build APK` workflow downloads it for the `all` and `arm64` builds and unpacks it into `ZalithLauncher/src/main`
  (`jniLibs/arm64-v8a/` and `assets/`). Without it the APK builds as before and the Rust Edition says the engine is not in the APK
  yet. When the engine workflow ends it starts `Build CI` by itself.
- The two Java files of the engine (`HorizonActivity`, `HorizonDocumentsProvider`) and its theme are copied unchanged from
  `packaging/android` of that tag (MIT). The engine calls `HorizonActivity` by name through JNI; ProGuard keeps `dev.horizon.android.**`.
- Manifest: `HorizonActivity` in its own process `:rust` (`lib_name` = `horizon_android`) and the documents provider
  `${packageName}.documents`.
- Needs Android 9 (API 28) or newer and an arm64 phone. Nothing of this has been run on a device yet: it is compiled by CI only.
- It does not read `.hmod` / `.hnmod` mods or the Pojarush `horizon-*.txt` files; the Plag tabs for them keep the files in
  `plag-rust/horizon/game` (26.4.1) and `game-26.3`, laid out like Pojarush, for a newer engine.

Source of the engine: https://github.com/Vasysik/horizon-android/tree/v0.7.8

## The game starts straight from Plag (no launcher screen of the engine)

The engine's own launcher screen (login, downloads, settings pages) is not used. The "Rust Engine" workflow patches the pinned
engine source with `rust-engine/patch_engine.py` before it builds:

- `rust-engine/plag.rs` is added to the engine as `crates/horizon-client/src/android/plag.rs`.
- `android_main` starts the game directly from `files/plag-launch.json` (offline name, optional session file, optional server) and
  never builds the original launcher. Without that file the activity stops with a short message.
- JNI functions `PlagBridge.nativeReady / nativeInstall / nativeProgress` (Java class `dev.horizon.android.PlagBridge`) let Plag's
  own screen download and prepare the game files from Mojang, with progress, using the engine's own installer code.
- Plag writes the session file (`name`, `uuid`, `access_token`, `user_type` msa or ely, `xuid`; mode 0600, read once and deleted
  by the game) from the account chosen in Plag, and the settings by category into `files/android-launcher.json`.

The changes are plain additions to MIT code; the engine's licence and notices stay in the APK.
