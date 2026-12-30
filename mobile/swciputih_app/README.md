# SwCiputih Android app

SwCiputih prepares WhatsApp Status videos and photos on-device, using the WAstatus Flutter client and its Android FFmpeg/native bridge. It preserves the WAstatus media processing, API delivery, and optional self-host WhatsApp bot runtime.

## Visual direction

The interface uses dark forest glassmorphism: layered deep-green gradients, softly blurred green light, translucent rounded panels, subtle borders, and restrained mint accents. Minecraft styling and tutorial poster screens are not used. See [GLASSMORPHISM_DESIGN.md](GLASSMORPHISM_DESIGN.md).

## Build

```bash
flutter pub get
flutter test
flutter build apk --flavor max --release --target-platform android-arm64
```

The `max` flavor includes the self-host WhatsApp runtime. Release signing must be configured with `android/key.properties` using `android/key.properties.example`. GitHub Actions builds the Android artifacts from this directory.

## Architecture

- `lib/screens/`: Flutter user interface and workflow state
- `lib/services/`: mobile API, native FFmpeg bridge, and self-host bridge
- `lib/models/`: media, quality, delivery, and processing models
- `android/`: native Android media processing and platform channels
- `selfhost/`: embedded Node.js WhatsApp bot
