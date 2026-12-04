# Sticky

[English](README.md) | [Türkçe](README.tr.md)

A free, open-source, ad-free WhatsApp sticker maker for Android. Forked from [snpack](https://github.com/25huizengek1/snpack).

## Features

- Single-screen, dark editor in the style of Snapseed: tool strip, looks, undo/redo, hold to compare with the original.
- **On-device background removal** (U-2-Net, LiteRT). The model is downloaded once on demand, so the app stays small. Images never leave your phone.
- Crop, rotate and mirror, brush to fix the cutout, text, outline, shadow and filters.
- Stickers are fitted to WhatsApp limits automatically: 512x512 WebP, at most 100 KB, 1 to 3 emojis, 3 to 30 stickers per pack.
- **GIF editor** (separate from the sticker editor): turn a GIF, animated WebP, video clip or a set of photos into a WhatsApp animated sticker pack (512x512 animated WebP, at most 500 KB, up to 10 s). Crop, frame editing, speed, text, filters. Can also save a copy as WebP or GIF.
- Optional Video URL source in the GIF editor (bundled yt-dlp) for YouTube, TikTok, Twitter/X and Instagram links, pasted or shared from another app; YouTube search included. Only the 10 seconds you pick are downloaded.
- English and Turkish, with a per-app language setting.
- **Google Drive backup** of every pack into a visible `Sticky` folder, with optional daily automatic backup.
- No ads, no tracking, no account required.

## Planned

- Cloud background removal option.

## Install

Download the latest APK from the [Releases](https://github.com/aybrkaknc/sticky/releases) page. The app is not distributed through any store.

## Build

Requirements: JDK 21, Android SDK 37.

```
./gradlew assembleDebug
./gradlew testDebugUnitTest detekt
```

Release builds read the signing key from the environment variables `SIGNING_KEYSTORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`.

## Privacy

Sticky has no analytics and no ads. Network use is optional and always started by you: downloading the background removal model, backing up to your own Google Drive.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## Credits

- [aybrkaknc](https://github.com/aybrkaknc): author and maintainer of Sticky.
- [25huizengek1](https://github.com/25huizengek1): author of the original snpack project this app is forked from.

## License

The source code of this project is licensed under the GNU GPLv3 licence, a copy is available in `LICENSE`.
