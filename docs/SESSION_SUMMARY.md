# Session summary (2026-12-05)

[Türkçe aşağıda / Turkish below](#oturum-özeti-2026-12-05)

## Done
- Video links: yt-dlp 0.18.1 (same as Seal), in-app update from Settings (nightly channel). YouTube streams directly; other hosts (TikTok) download a small local preview first because the CDN returns 403 to the player. Not yet confirmed on a phone with a real TikTok link.
- GIF source sheet: Photos and Gallery merged into one "Gallery" button.
- Home: lowercase "sticky" title with star badge; consistent gap between back arrow and title; compact fanned pack cards with a dashed empty state and a plus tile.
- Design system: stepped shadows (`stepShadow`), press haptics (`PressHaptic`), animated button colors, screen slide+fade transitions, dialog fade+scale-in, Glide cross-fade, list `animateItem`.
- Dialogs: new template for all dialogs (tilted badge, sticker title, body, `DialogButton`s). Danger actions (delete, discard, disconnect) are red, others amber. `StickyDialog` takes `badge`, `danger` and a `String` title.

## Open
- Verify TikTok preview on the phone.
- Dark theme and the red delete dialog not checked visually after the dialog redesign.
- Toast -> Snackbar, sheet animation, and `VideoRangePicker` using `StickyDialogFrame` are not done.
- Instagram needs cookie support.

---

# Oturum özeti (2026-12-05)

## Yapılanlar
- Video bağlantıları: yt-dlp 0.18.1 (Seal ile aynı), Ayarlar'dan uygulama içi güncelleme (nightly kanalı). YouTube doğrudan akar; diğer siteler (TikTok) CDN oynatıcıya 403 verdiği için önce küçük yerel önizleme indirir. Gerçek TikTok bağlantısıyla telefonda henüz doğrulanmadı.
- GIF kaynak sayfası: Fotoğraflar ve Galeri tek "Galeri" düğmesinde birleşti.
- Ana sayfa: küçük harfli "sticky" başlığı ve yıldız rozeti; geri oku ile başlık arası tutarlı boşluk; fanlı kompakt paket kartları, kesikli boş durum ve artı karosu.
- Tasarım sistemi: kademeli gölgeler (`stepShadow`), basma titreşimi (`PressHaptic`), animasyonlu buton renkleri, ekran kayma+solma geçişleri, diyalog solma+ölçek girişi, Glide çapraz geçiş, liste `animateItem`.
- Diyaloglar: tüm diyaloglar için yeni şablon (eğik rozet, sticker başlık, gövde, `DialogButton`). Tehlikeli işlemler (sil, vazgeç, bağlantıyı kes) kırmızı, diğerleri amber. `StickyDialog` artık `badge`, `danger` ve `String` başlık alır.

## Açık işler
- TikTok önizlemesini telefonda doğrula.
- Diyalog yenilemesinden sonra koyu tema ve kırmızı silme diyaloğu görsel olarak kontrol edilmedi.
- Toast -> Snackbar, sheet animasyonu ve `VideoRangePicker`'ın `StickyDialogFrame` kullanması yapılmadı.
- Instagram için çerez desteği gerekli.
