# SwCiputih Minecraft + WAstatus integration

## Project roles
- `WAstatus-main/mobile/statusdrop_app` is the Android app runtime and source of WAstatus Flutter logic, models, native FFmpeg bridge, media processing flow, API delivery and optional self-host WhatsApp bot.
- The root `app/` Kotlin Jetpack Compose project is the SwCiputih Minecraft product/UI reference. Its Minecraft hero, stone texture, launcher artwork and empty-chest art are reused by the Flutter client.

## Applied integration
- Flutter app title, launcher identity and release application ID use **SwCiputih** (`com.swciputih.minecraft`).
- `max` is the default build flavor and the canonical release package, so the self-host WhatsApp bot/runtime is included by default. The `global` flavor remains available as a separate build.
- Reused original SwCiputih Minecraft art for the home banner, background and launcher icon.
- Removed the illustrated tutorial/poster screens and their bundled tutorial assets.
- The quality profiles remain inside the media preparation stage and are shown only after a media selection exists.
- Kept WAstatus processing, FFmpeg, native bridge, delivery API, models, and self-host implementation in place.

## Build
Run from `WAstatus-main/mobile/statusdrop_app`:

```bash
flutter pub get
flutter test
flutter build apk --flavor max --release
```

The existing Android Gradle tasks still fetch and verify the ARM64 Node runtime and bundle the self-host bot. A release signing keystore must be configured as described in `android/key.properties.example`.
