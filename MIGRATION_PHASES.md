# SwCiputih migration phases

1. **Clean project structure:** the original Kotlin UI source was removed from the active app tree; the repository is based on the WAstatus Flutter, native Android, API and self-host code.
2. **Adopt WAstatus engine:** Flutter workflows, models, services, FFmpeg bridge, backend and self-host runtime remain the application foundation.
3. **Visual redesign:** Minecraft styling has been retired. The Flutter screens now use the dark forest glassmorphism direction documented in `mobile/swciputih_app/GLASSMORPHISM_DESIGN.md`.

The Android build workflow is `.github/workflows/build-android-apk.yml`. It builds the `max` and `global` debug APK artifacts using GitHub Actions.
