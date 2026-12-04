# Sticky

[English](README.md) | [Türkçe](README.tr.md)

Android için ücretsiz, açık kaynaklı, reklamsız WhatsApp çıkartma yapıcı. [snpack](https://github.com/25huizengek1/snpack) projesinden çatallandı.

## Özellikler

- Snapseed tarzı, tek ekranlı, koyu editör: araç şeridi, görünümler, geri al/yinele, orijinalle karşılaştırmak için basılı tutma.
- **Cihaz üzerinde arka plan kaldırma** (U-2-Net, LiteRT). Model ilk kullanımda bir kez indirilir, böylece uygulama küçük kalır. Görseller telefondan çıkmaz.
- Kırpma, döndürme, aynalama, kesimi düzeltmek için fırça, yazı, kenarlık, gölge ve filtreler.
- Çıkartmalar WhatsApp sınırlarına otomatik uydurulur: 512x512 WebP, en fazla 100 KB, 1 ila 3 emoji, pakette 3 ila 30 çıkartma.
- **GIF editörü** (çıkartma editöründen ayrı): GIF, hareketli WebP, video kesiti veya bir grup fotoğrafı WhatsApp hareketli çıkartma paketine çevirir (512x512 hareketli WebP, en fazla 500 KB, en fazla 10 sn). Kırpma, kare düzenleme, hız, yazı, filtreler. Kopyayı WebP veya GIF olarak da kaydedebilir.
- GIF editöründe isteğe bağlı Video bağlantısı kaynağı (yerleşik yt-dlp): YouTube, TikTok, Twitter/X ve Instagram bağlantıları yapıştırılabilir veya başka uygulamadan paylaşılabilir; YouTube araması da var. Yalnızca seçtiğin 10 saniye indirilir.
- İngilizce ve Türkçe, uygulama bazlı dil ayarıyla.
- **Google Drive yedeği**: tüm paketler Drive'ında görünür bir `Sticky` klasörüne yedeklenir, isteğe bağlı günlük otomatik yedek.
- Reklam yok, takip yok, hesap zorunlu değil.

## Planlananlar

- Bulutta arka plan kaldırma seçeneği.

## Kurulum

Son APK'yı [Releases](https://github.com/aybrkaknc/sticky/releases) sayfasından indir. Uygulama hiçbir mağazada dağıtılmaz.

## Derleme

Gereksinimler: JDK 21, Android SDK 37.

```
./gradlew assembleDebug
./gradlew testDebugUnitTest detekt
```

Sürüm derlemeleri imzalama anahtarını `SIGNING_KEYSTORE_FILE`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` ve `SIGNING_KEY_PASSWORD` ortam değişkenlerinden okur.

## Gizlilik

Sticky'de analiz aracı ve reklam yoktur. Ağ kullanımı isteğe bağlıdır ve her zaman senin başlattığın işlemlerdir: arka plan kaldırma modelini indirme, kendi Google Drive'ına yedekleme.

## Katkıda bulunma

[CONTRIBUTING.md](CONTRIBUTING.md) dosyasına bak.

## Emeği geçenler

- [aybrkaknc](https://github.com/aybrkaknc): Sticky'nin yazarı ve geliştiricisi.
- [25huizengek1](https://github.com/25huizengek1): bu uygulamanın çatallandığı özgün snpack projesinin yazarı.

## Lisans

Bu projenin kaynak kodu GNU GPLv3 lisansı altındadır, bir kopyası `LICENSE` dosyasındadır.
