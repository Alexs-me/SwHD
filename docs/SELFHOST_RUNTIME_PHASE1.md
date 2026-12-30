# Self-host runtime — Phase 1

## What changed

- Added a JNI entry point that calls `node::Start(...)` from the embedded nodejs-mobile library.
- `SelfHostService` now starts Node.js on a dedicated background thread in the existing `:selfhost` process.
- The Node bootstrap receives `SD_DATA_DIR`, `SD_TMP_DIR`, and `SD_CLIPS_DIR`, changes to the private self-host project directory, and launches `main.js`.
- Asset deployment now copies the complete `assets/selfhost` tree, including production `node_modules`, instead of copying only the three JavaScript/JSON files.
- The GitHub Actions workflow fetches the `arm64-v8a` `libnode.so` and matching Node headers, then CMake builds the JNI shim.
- Gradle packages only `arm64-v8a` and links the native shim against `libnode`.

## Build pipeline

The CI workflow installs production npm dependencies before Gradle packages Android assets. The nodejs-mobile archive must contain both `bin/arm64-v8a/libnode.so` (or the equivalent ABI folder layout) and `include/node/node.h`.

## Validation status

- JavaScript syntax checks: passed for `main.js` and `bot.mjs`.
- Android manifest XML and `package.json`: parsed successfully.
- Static checks for ARM64 filtering, CMake/JNI wiring, runtime bootstrap, environment variables, and `node_modules` deployment: passed.
- Full Android build: not run successfully in this environment because Gradle could not download its distribution (`UnknownHostException` for `services.gradle.org`).
- Runtime/WhatsApp pairing: must still be verified on an ARM64 Android device. This phase wires the runtime start path; it does not claim a successful real-device WhatsApp session.

## Important

Do not remove FFmpeg or the existing pairing/delivery UI in this phase. Those changes belong to later refactor phases after the self-host runtime is confirmed working on-device.
