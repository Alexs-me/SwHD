# Self-host startup and pairing UI fix

- The app no longer reads `bridge.json` immediately after calling `startForegroundService`.
- Startup now waits up to 20 seconds for the bot to bind its local TCP server and write `bridge.json`.
- A stale bridge file is checked once and cleared before starting a new runtime if it cannot be used.
- The WhatsApp phone-number field is visible before the bridge connects, matching the reference app's flow.
- Pairing-code and QR actions remain disabled until the embedded bot is connected.
- This is a source-level change. A full Android Gradle build and on-device WhatsApp pairing test are still required.
