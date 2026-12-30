# SwCiputih self-host runtime integration

The self-host implementation follows the Android runtime architecture in the supplied
WAstatus project while retaining SwCiputih's Kotlin/Compose screens and navigation.

## Runtime architecture

- `app/src/main/AndroidManifest.xml` runs `SelfHostService` in the isolated `:selfhost` process.
- `NodeRunner` loads the JNI shim `libstatusdrop_node.so`; that shim links to the pinned
  nodejs-mobile `libnode.so` and invokes `node::Start()` exactly once.
- JNI argv is copied into one contiguous allocation, as required by the node/libuv startup path.
- stdout/stderr from Node are forwarded to Android logcat.
- The service sets `SD_DATA_DIR`, `SD_TMP_DIR`, and `SD_CLIPS_DIR` before Node starts.
- Node runs `main.js`, which installs the Node 18 compatibility shims and loads the bundled bot.
- `bot.mjs` writes `bridge.json` only after its local TCP server has successfully bound.
- If Node exits or fails, only the `:selfhost` process is terminated; the main UI process remains isolated.

## Bot build

`selfhost/src/bot.mjs` and `selfhost/src/main.js` are the maintained inputs.
GitHub Actions runs `npm ci` and `npm run bundle`; `selfhost/build.mjs` uses esbuild
to bundle Baileys and its runtime dependencies into `app/src/main/assets/selfhost/bot.mjs`.
The Android APK therefore does not need a `node_modules` directory. Third-party
package notices are emitted to `THIRD_PARTY_LICENSES.txt`.

The Baileys version and npm dependency graph are pinned by `selfhost/package.json`
and `selfhost/package-lock.json`. The nodejs-mobile Android archive is pinned to
v18.20.4 and verified by SHA-256 in the workflow.

## Validation status

Static source checks can be run locally. A real Android build and on-device pairing
test still need to run in GitHub Actions and on an ARM64 device. This archive does
not claim a successful Android build or WhatsApp pairing until those tests pass.
