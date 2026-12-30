# SwCiputih Minecraft integration

The Android application runtime is the Flutter client under `mobile/statusdrop_app`, based on WAstatus-main. It retains the WAstatus media workflow, FFmpeg/native video bridge, delivery API, models and optional self-host WhatsApp bot/runtime.

The original SwCiputih Kotlin/Jetpack Compose project is retained in the companion source archive as the product/UI reference. Its Minecraft palette, pixel styling, hero/background artwork, launcher art and typefaces are used by the Flutter client.

The final application identity is SwCiputih (`com.swciputih.minecraft` for the canonical `max` release flavor). The `max` flavor is the default and includes self-host delivery. Tutorial poster screens/assets have been removed, and quality profiles appear only after media is selected.

See `mobile/statusdrop_app/SWCIPUTIH_INTEGRATION.md` and the archive-root `SWCIPUTIH_INTEGRATION_README.md` for build instructions and verification notes.
