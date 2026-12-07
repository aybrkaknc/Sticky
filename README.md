<a id="readme-top"></a>

[![Contributors][contributors-shield]][contributors-url]
[![Forks][forks-shield]][forks-url]
[![Stargazers][stars-shield]][stars-url]
[![Issues][issues-shield]][issues-url]
[![License][license-shield]][license-url]

<br />
<div align="center">
  <img src="docs/icon.svg" alt="Logo" width="96" height="96">
  <h3 align="center">Sticky</h3>
  <p align="center">
    A free, open-source, ad-free WhatsApp sticker maker for Android.
    <br />
    <br />
    <a href="README.tr.md">Türkçe</a>
    |
    <a href="https://github.com/aybrkaknc/Sticky/issues/new?labels=bug">Report Bug</a>
    |
    <a href="https://github.com/aybrkaknc/Sticky/issues/new?labels=enhancement">Request Feature</a>
  </p>
</div>

<details>
  <summary>Table of Contents</summary>
  <ul>
    <li><a href="#about">About The Project</a>
      <ul>
        <li><a href="#built-with">Built With</a></li>
      </ul>
    </li>
    <li><a href="#getting-started">Getting Started</a>
      <ul>
        <li><a href="#prerequisites">Prerequisites</a></li>
        <li><a href="#installation">Installation</a></li>
      </ul>
    </li>
    <li><a href="#usage">Usage</a></li>
    <li><a href="#privacy">Privacy</a></li>
    <li><a href="#roadmap">Roadmap</a></li>
    <li><a href="#contributing">Contributing</a></li>
    <li><a href="#license">License</a></li>
    <li><a href="#contact">Contact</a></li>
    <li><a href="#acknowledgments">Acknowledgments</a></li>
  </ul>
</details>

<a id="about"></a>
## About The Project

Sticky turns your pictures, GIFs and video clips into WhatsApp sticker packs.

<p align="center">
  <img src="docs/images/demo.gif" alt="Adding an outline to a sticker" width="200">
  <img src="docs/images/packs.png" alt="Sticker packs" width="200">
  <img src="docs/images/search.png" alt="Ready-made sticker search" width="200">
  <img src="docs/images/editor.png" alt="Sticker editor" width="200">
</p>

> **Free means free.**
> - **No ads.** No banners, no full-screen videos, no "watch an ad to continue".
> - **No money requests.** The app never nags you to pay or donate.
> - **No premium subscription.** Basic features are not locked behind a paywall, and neither is anything else. Every feature is open to everyone.

- Single-screen, dark editor in the style of Snapseed: tool strip, looks, undo/redo, hold to compare with the original.
- **On-device background removal** (U-2-Net, LiteRT). The model is downloaded once on demand, so the app stays small. Images never leave your phone.
- Crop, rotate and mirror, brush to fix the cutout, text, outline, shadow and filters.
- Stickers are fitted to WhatsApp limits automatically: 512x512 WebP, at most 100 KB, 1 to 3 emojis, 3 to 30 stickers per pack.
- **GIF editor** (separate from the sticker editor): turn a GIF, animated WebP, video clip or a set of photos into a WhatsApp animated sticker pack (512x512 animated WebP, at most 500 KB, up to 10 s). Crop, frame editing, speed, text, filters. Can also save a copy as WebP or GIF.
- Optional Video URL source in the GIF editor (bundled yt-dlp) for YouTube, TikTok, Twitter/X and Instagram links, pasted or shared from another app; YouTube search included. Only the 10 seconds you pick are downloaded.
- English and Turkish, with a per-app language setting.
- **Google Drive backup** of every pack into a visible `Sticky` folder, with optional daily automatic backup.
- No ads, no tracking, no account required.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="built-with"></a>
### Built With

* [![Kotlin][kotlin-badge]][kotlin-site]
* [![Jetpack Compose][compose-badge]][compose-site]
* [![Android][android-badge]][android-site]
* [LiteRT](https://ai.google.dev/edge/litert), [Room](https://developer.android.com/training/data-storage/room), [Glide](https://github.com/bumptech/glide), [libwebp](https://chromium.googlesource.com/webm/libwebp), [yt-dlp](https://github.com/yt-dlp/yt-dlp)

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="getting-started"></a>
## Getting Started

Install an APK, or build the app yourself.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="prerequisites"></a>
### Prerequisites

* To use the app: Android 7.0 or newer and WhatsApp or WhatsApp Business.
* To build it: JDK 21 and Android SDK 37.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="installation"></a>
### Installation

APKs are published on the [Releases](https://github.com/aybrkaknc/Sticky/releases) page. The app is not distributed through any store. If no release is listed yet, build from source:

```sh
git clone https://github.com/aybrkaknc/Sticky.git
cd Sticky
./gradlew assembleDebug
```

Release builds read the signing key from the environment variables `SIGNING_KEYSTORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="usage"></a>
## Usage

1. Create a pack.
2. Add stickers from your gallery, the built-in search or the GIF editor.
3. Edit each one and pick its emojis.
4. Once the pack has at least 3 stickers, add it to WhatsApp.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="privacy"></a>
## Privacy

Sticky has no analytics and no ads. The network is used only for these features:

- Downloading the background removal and smart selection models from Hugging Face.
- Sticker and GIF search: your query goes to Tenor or Giphy, and emoji art comes from public CDNs. Opening the GIF source sheet loads popular GIFs from Tenor.
- Video and GIF links, and YouTube search: your query or link goes to the site concerned. yt-dlp updates itself when you first use it.
- Google Drive backup to your own account, including the daily automatic backup if you turn it on.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="roadmap"></a>
## Roadmap

- [ ] Cloud background removal option

See the [open issues](https://github.com/aybrkaknc/Sticky/issues) for proposed features and known issues.

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="contributing"></a>
## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) before you open a pull request. Run the checks first:

```sh
./gradlew testDebugUnitTest detekt
```

<a href="https://github.com/aybrkaknc/Sticky/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=aybrkaknc/Sticky" alt="contrib.rocks" />
</a>

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="license"></a>
## License

Distributed under the GNU GPLv3. See [LICENSE](LICENSE).

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="contact"></a>
## Contact

[aybrkaknc](https://github.com/aybrkaknc): author and maintainer

Project link: [https://github.com/aybrkaknc/Sticky](https://github.com/aybrkaknc/Sticky)

<p align="right">(<a href="#readme-top">back to top</a>)</p>

<a id="acknowledgments"></a>
## Acknowledgments

* [25huizengek1](https://github.com/25huizengek1): author of [snpack](https://github.com/25huizengek1/snpack), the project this app is forked from
* [Fluent Emoji](https://github.com/microsoft/fluentui-emoji) (MIT): the emoji art in the screenshots
* [Best-README-Template](https://github.com/aybrkaknc/Best-README-Template)

<p align="right">(<a href="#readme-top">back to top</a>)</p>

[contributors-shield]: https://img.shields.io/github/contributors/aybrkaknc/Sticky.svg?style=for-the-badge
[contributors-url]: https://github.com/aybrkaknc/Sticky/graphs/contributors
[forks-shield]: https://img.shields.io/github/forks/aybrkaknc/Sticky.svg?style=for-the-badge
[forks-url]: https://github.com/aybrkaknc/Sticky/network/members
[stars-shield]: https://img.shields.io/github/stars/aybrkaknc/Sticky.svg?style=for-the-badge
[stars-url]: https://github.com/aybrkaknc/Sticky/stargazers
[issues-shield]: https://img.shields.io/github/issues/aybrkaknc/Sticky.svg?style=for-the-badge
[issues-url]: https://github.com/aybrkaknc/Sticky/issues
[license-shield]: https://img.shields.io/github/license/aybrkaknc/Sticky.svg?style=for-the-badge
[license-url]: https://github.com/aybrkaknc/Sticky/blob/master/LICENSE
[kotlin-badge]: https://img.shields.io/badge/Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white
[kotlin-site]: https://kotlinlang.org/
[compose-badge]: https://img.shields.io/badge/Jetpack_Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white
[compose-site]: https://developer.android.com/compose
[android-badge]: https://img.shields.io/badge/Android_7.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white
[android-site]: https://developer.android.com/
