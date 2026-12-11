# Smooth Client – build on GitHub (based on ZalithLauncher 2, GPLv3)

Fixed setup: Minecraft 1.16.5 + Fabric Loader 0.18.4, Java 8, **Krypton Wrapper (NG-GL4ES) as the only renderer**, arm64-v8a only.

## Build the APK with GitHub Actions (no PC needed)
1. Create a new empty repository on github.com (private is fine).
2. Upload ALL files of this project (keep the hidden `.github` folder!). Easiest: on a PC
   `git init && git add -A && git commit -m init && git branch -M main && git remote add origin <repo-url> && git push -u origin main`
3. Open the repo -> **Actions** tab -> "Build Smooth Client (arm64 APK)". It starts on every push;
   you can also press **Run workflow**.
4. When it is green (about 20-40 min the first time), open the run and download the artifact
   **SmoothClient-arm64-debug-apk** (a zip that contains the APK). Install the APK on the phone.
If the run is red, open the failed step and send me the last ~40 lines of the log.

Microsoft login needs your own Azure app client id: add it as repository secret `OAUTH_CLIENT_ID`
(Settings -> Secrets and variables -> Actions). Offline accounts work without it.

## Build locally instead
JDK 21, Android SDK, NDK 25.2.9519653, Rust + `rustup target add aarch64-linux-android`, `cargo install cargo-ndk`:
`./gradlew :ZalithLauncher:assembleDebug -Darch=arm64`

## What was removed / changed vs. upstream
- Renderers: all removed except Krypton Wrapper (classes, MobileGlues / Kopper-Zink / SPIRV-Cross / SimpleFPEWrapper aars,
  OSMesa x3, GL4ES 1.1.4, VirGL, Freedreno/Turnip, ANGLE, shaderconv, Vulkan layer libs, their license entries).
- Java: only Java 8 bundled. Build: arm64 only (also for the Rust PetLib).
- UI: Smooth sidebar + Home / Skin / Download / Settings (`ui/smooth/`), optional Simply Optimized 1.16.5 modpack installer.
- No automatic network requests at startup.

## NOT verified
This was written without a compiler or a device: compilation, UI, install flow, launch with Krypton Wrapper,
Sodium 0.2.0 + Krypton, Fabric Loader 0.18.4 on Java 8.
