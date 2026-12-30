# SwCiputih

SwCiputih is the branded Android client built on the WAstatus application engine. Flutter is the primary Android UI/runtime; native Android code provides the FFmpeg media-processing bridge, while the Node.js self-host service supports the optional WhatsApp bot delivery flow.

## UI direction

The visual identity is dark forest glassmorphism, inspired by the supplied reference image. Minecraft styling is retired. The UI uses translucent rounded surfaces, subtle glass borders, soft blurred green ambient lighting, and clean typography. The plant-store content in the reference is not copied; only its visual language is adapted to WAstatus features.

## Build Android APK

```bash
cd mobile/swciputih_app
flutter pub get
flutter test
flutter build apk --flavor max --release --target-platform android-arm64
```

GitHub Actions builds debug APK artifacts on pushes to `main` and manual workflow dispatch. Release signing must be configured before producing a distributable signed release APK.

See [mobile/swciputih_app/README.md](mobile/swciputih_app/README.md), [mobile/swciputih_app/GLASSMORPHISM_DESIGN.md](mobile/swciputih_app/GLASSMORPHISM_DESIGN.md), and [SELF_HOSTING.md](SELF_HOSTING.md).
