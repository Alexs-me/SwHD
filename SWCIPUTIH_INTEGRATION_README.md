# SwCiputih Minecraft — WAstatus integration

The integrated Android client lives in `WAstatus-main/mobile/statusdrop_app`.

- WAstatus Flutter services, models, FFmpeg/native bridge, media workflow, API delivery and self-host WhatsApp bot remain the application engine.
- The SwCiputih Kotlin project at the archive root is retained as the original UI/asset reference.
- The Flutter client now uses SwCiputih branding, Minecraft artwork, a dark pixel theme, and the original Minecraft launcher artwork.
- Illustrated tutorial posters and tutorial screens have been removed.
- Quality profiles remain hidden until media is selected.
- The default Android flavor is `max`, so the self-host bot/runtime is included in the normal release build.

## Build

From `WAstatus-main/mobile/statusdrop_app`:

```bash
flutter pub get
flutter test
flutter build apk --flavor max --release
```

The existing Gradle build downloads and verifies the ARM64 Node runtime and bundles the self-host bot. Configure release signing using `android/key.properties.example`.

**Build verification note:** Flutter and Dart SDKs were not available in the editing environment, so this source integration has not been compiled into an APK here. Run the commands above and test the resulting APK on an ARM64 Android device before distributing it.
