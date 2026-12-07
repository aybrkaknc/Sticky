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
    Android için ücretsiz, açık kaynaklı, reklamsız WhatsApp çıkartma yapıcı.
    <br />
    <br />
    <a href="README.md">English</a>
    |
    <a href="https://github.com/aybrkaknc/Sticky/issues/new?labels=bug">Hata Bildir</a>
    |
    <a href="https://github.com/aybrkaknc/Sticky/issues/new?labels=enhancement">Özellik İste</a>
  </p>
</div>

<details>
  <summary>İçindekiler</summary>
  <ul>
    <li><a href="#about">Proje Hakkında</a>
      <ul>
        <li><a href="#built-with">Kullanılan Teknolojiler</a></li>
      </ul>
    </li>
    <li><a href="#getting-started">Başlarken</a>
      <ul>
        <li><a href="#prerequisites">Gereksinimler</a></li>
        <li><a href="#installation">Kurulum</a></li>
      </ul>
    </li>
    <li><a href="#usage">Kullanım</a></li>
    <li><a href="#privacy">Gizlilik</a></li>
    <li><a href="#roadmap">Yol Haritası</a></li>
    <li><a href="#contributing">Katkıda Bulunma</a></li>
    <li><a href="#license">Lisans</a></li>
    <li><a href="#contact">İletişim</a></li>
    <li><a href="#acknowledgments">Emeği Geçenler</a></li>
  </ul>
</details>

<a id="about"></a>
## Proje Hakkında

Sticky; görsellerini, GIF'lerini ve video kesitlerini WhatsApp çıkartma paketlerine çevirir.

<p align="center">
  <img src="docs/images/demo.gif" alt="Çıkartmaya kenarlık ekleme" width="200">
  <img src="docs/images/packs.png" alt="Çıkartma paketleri" width="200">
  <img src="docs/images/search.png" alt="Hazır çıkartma arama" width="200">
  <img src="docs/images/editor.png" alt="Çıkartma editörü" width="200">
</p>

> **Ücretsiz, gerçekten ücretsiz.**
> - **Reklam yok.** Afiş yok, tam ekran video yok, "devam etmek için reklam izle" yok.
> - **Para isteme yok.** Uygulama ikide bir ödeme veya bağış istemez.
> - **Premium abonelik yok.** En basit özellikler için bile, başka hiçbir şey için de ödeme duvarı yok. Her özellik herkese açık.

- Snapseed tarzı, tek ekranlı, koyu editör: araç şeridi, görünümler, geri al/yinele, orijinalle karşılaştırmak için basılı tutma.
- **Cihaz üzerinde arka plan kaldırma** (U-2-Net, LiteRT). Model ilk kullanımda bir kez indirilir, böylece uygulama küçük kalır. Görseller telefondan çıkmaz.
- Kırpma, döndürme, aynalama, kesimi düzeltmek için fırça, yazı, kenarlık, gölge ve filtreler.
- Çıkartmalar WhatsApp sınırlarına otomatik uydurulur: 512x512 WebP, en fazla 100 KB, 1 ila 3 emoji, pakette 3 ila 30 çıkartma.
- **GIF editörü** (çıkartma editöründen ayrı): GIF, hareketli WebP, video kesiti veya bir grup fotoğrafı WhatsApp hareketli çıkartma paketine çevirir (512x512 hareketli WebP, en fazla 500 KB, en fazla 10 sn). Kırpma, kare düzenleme, hız, yazı, filtreler. Kopyayı WebP veya GIF olarak da kaydedebilir.
- GIF editöründe isteğe bağlı Video bağlantısı kaynağı (yerleşik yt-dlp): YouTube, TikTok, Twitter/X ve Instagram bağlantıları yapıştırılabilir veya başka uygulamadan paylaşılabilir; YouTube araması da var. Yalnızca seçtiğin 10 saniye indirilir.
- İngilizce ve Türkçe, uygulama bazlı dil ayarıyla.
- **Google Drive yedeği**: tüm paketler Drive'ında görünür bir `Sticky` klasörüne yedeklenir, isteğe bağlı günlük otomatik yedek.
- Reklam yok, takip yok, hesap zorunlu değil.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="built-with"></a>
### Kullanılan Teknolojiler

* [![Kotlin][kotlin-badge]][kotlin-site]
* [![Jetpack Compose][compose-badge]][compose-site]
* [![Android][android-badge]][android-site]
* [LiteRT](https://ai.google.dev/edge/litert), [Room](https://developer.android.com/training/data-storage/room), [Glide](https://github.com/bumptech/glide), [libwebp](https://chromium.googlesource.com/webm/libwebp), [yt-dlp](https://github.com/yt-dlp/yt-dlp)

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="getting-started"></a>
## Başlarken

Bir APK kur veya uygulamayı kendin derle.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="prerequisites"></a>
### Gereksinimler

* Uygulamayı kullanmak için: Android 7.0 veya üstü ve WhatsApp ya da WhatsApp Business.
* Derlemek için: JDK 21 ve Android SDK 37.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="installation"></a>
### Kurulum

APK'lar [Releases](https://github.com/aybrkaknc/Sticky/releases) sayfasında yayınlanır. Uygulama hiçbir mağazada dağıtılmaz. Henüz sürüm listelenmiyorsa kaynaktan derle:

```sh
git clone https://github.com/aybrkaknc/Sticky.git
cd Sticky
./gradlew assembleDebug
```

Sürüm derlemeleri imzalama anahtarını `SIGNING_KEYSTORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` ve `SIGNING_KEY_PASSWORD` ortam değişkenlerinden okur.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="usage"></a>
## Kullanım

1. Bir paket oluştur.
2. Galerinden, yerleşik aramadan veya GIF editöründen çıkartma ekle.
3. Her birini düzenle ve emojilerini seç.
4. Pakette en az 3 çıkartma olunca WhatsApp'a ekle.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="privacy"></a>
## Gizlilik

Sticky'de analiz aracı ve reklam yoktur. Ağ yalnızca şu özellikler için kullanılır:

- Arka plan kaldırma ve akıllı seçim modellerini Hugging Face'ten indirme.
- Çıkartma ve GIF arama: aradığın metin Tenor veya Giphy'ye gider, emoji görselleri herkese açık CDN'lerden gelir. GIF kaynak sayfasını açınca Tenor'dan popüler GIF'ler yüklenir.
- Video ve GIF bağlantıları ile YouTube araması: aradığın metin veya bağlantı ilgili siteye gider. yt-dlp ilk kullanımda kendini günceller.
- Kendi hesabına Google Drive yedeği, açarsan günlük otomatik yedek dahil.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="roadmap"></a>
## Yol Haritası

- [ ] Bulutta arka plan kaldırma seçeneği

Önerilen özellikler ve bilinen sorunlar için [açık issue'lara](https://github.com/aybrkaknc/Sticky/issues) bak.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="contributing"></a>
## Katkıda Bulunma

Pull request açmadan önce [CONTRIBUTING.md](CONTRIBUTING.md) dosyasına bak. Önce kontrolleri çalıştır:

```sh
./gradlew testDebugUnitTest detekt
```

<a href="https://github.com/aybrkaknc/Sticky/graphs/contributors">
  <img src="https://contrib.rocks/image?repo=aybrkaknc/Sticky" alt="contrib.rocks" />
</a>

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="license"></a>
## Lisans

GNU GPLv3 ile dağıtılır. [LICENSE](LICENSE) dosyasına bak.

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="contact"></a>
## İletişim

[aybrkaknc](https://github.com/aybrkaknc): yazar ve geliştirici

Proje bağlantısı: [https://github.com/aybrkaknc/Sticky](https://github.com/aybrkaknc/Sticky)

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

<a id="acknowledgments"></a>
## Emeği Geçenler

* [25huizengek1](https://github.com/25huizengek1): bu uygulamanın çatallandığı [snpack](https://github.com/25huizengek1/snpack) projesinin yazarı
* [Fluent Emoji](https://github.com/microsoft/fluentui-emoji) (MIT): ekran görüntülerindeki emoji çizimleri
* [Best-README-Template](https://github.com/aybrkaknc/Best-README-Template)

<p align="right">(<a href="#readme-top">başa dön</a>)</p>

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
