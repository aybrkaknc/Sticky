# Session summary (2026-12-05)

[Türkçe aşağıda / Turkish below](#oturum-özeti-2026-12-05)

## Done
- Video links: yt-dlp 0.18.1 (same as Seal), in-app update from Settings (nightly channel). YouTube streams directly; other hosts (TikTok) download a small local preview first because the CDN returns 403 to the player. Not yet confirmed on a phone with a real TikTok link.
- GIF source sheet: Photos and Gallery merged into one "Gallery" button.
- Home: lowercase "sticky" title with star badge (thin 1.5dp outline); consistent gap between back arrow and title. Tapping the home and pack-screen titles sends a water ripple through the letters and star (`StickerTitle(ripple = true)`).
- Pack card: two rows, no publisher line. Row one is tray icon and title; row two is a fan of up to seven slots (stickers first, then dashed empties, 1.5dp borders) with a straight plus tile pinned right, 12dp clear of the fan, showing `+N` on overflow. Pressing the card sends a water ripple across the plus tile, releasing springs it out.
- Design system: buttons, cards and dialogs are flat (no shadows; press shrinks to 0.97 via `pressScale`); stepped shadows (`stepShadow`) remain on snackbar, text field and title/label/mark. Press haptics (`PressHaptic`), animated button colors, screen slide+fade transitions, dialog fade+scale-in, Glide cross-fade, list `animateItem`.
- WhatsApp pack-size limit message is now a dialog; settings group labels keep descenders inside the border.
- Dialogs: new template for all dialogs (tilted badge, sticker title, body, `DialogButton`s). Danger actions (delete, discard, disconnect) are red, others amber. `StickyDialog` takes `badge`, `danger` and a `String` title.

## Open
- Verify TikTok preview on the phone.
- Dark theme and the red delete dialog not checked visually after the dialog redesign.
- Toast -> Snackbar, sheet animation, and `VideoRangePicker` using `StickyDialogFrame` are not done.
- Instagram needs cookie support.
- Install on a physical phone (none connected this session); only the emulator has the current build.
- Pack card with more stickers than slots (`+N`) not checked on screen.
- `CLAUDE.md` is still untracked.

---

# Oturum özeti (2026-12-05)

## Yapılanlar
- Video bağlantıları: yt-dlp 0.18.1 (Seal ile aynı), Ayarlar'dan uygulama içi güncelleme (nightly kanalı). YouTube doğrudan akar; diğer siteler (TikTok) CDN oynatıcıya 403 verdiği için önce küçük yerel önizleme indirir. Gerçek TikTok bağlantısıyla telefonda henüz doğrulanmadı.
- GIF kaynak sayfası: Fotoğraflar ve Galeri tek "Galeri" düğmesinde birleşti.
- Ana sayfa: küçük harfli "sticky" başlığı ve yıldız rozeti (ince 1.5dp kontur); geri oku ile başlık arası tutarlı boşluk. Ana sayfa ve paket ekranı başlığına dokununca harflerin ve yıldızın içinde su dalgası yayılır (`StickerTitle(ripple = true)`).
- Paket kartı: iki satır, yayıncı satırı yok. Birinci satır tepsi simgesi ve başlık; ikinci satır en fazla yedi yuvalı fan (önce stickerlar, sonra kesikli boşlar, 1.5dp kenarlık) ve sağa yaslı, fandan 12dp ayrı düz artı kutusu; fazlası `+N` yazar. Karta basınca artı kutusunun içine su dalgası yayılır, bırakınca kutu yaylanıp fırlar.
- Tasarım sistemi: düğme, kart ve diyaloglar düz (gölgesiz; basınca `pressScale` ile 0.97'ye küçülür); kademeli gölge (`stepShadow`) snackbar, metin alanı ve başlık/etiket/işaretçide kalır. Basma titreşimi (`PressHaptic`), animasyonlu buton renkleri, ekran kayma+solma geçişleri, diyalog solma+ölçek girişi, Glide çapraz geçiş, liste `animateItem`.
- WhatsApp paket boyutu uyarısı artık diyalog; ayar grup etiketlerinde aşağı inen harfler kenarlığın içinde kalır.
- Diyaloglar: tüm diyaloglar için yeni şablon (eğik rozet, sticker başlık, gövde, `DialogButton`). Tehlikeli işlemler (sil, vazgeç, bağlantıyı kes) kırmızı, diğerleri amber. `StickyDialog` artık `badge`, `danger` ve `String` başlık alır.

## Açık işler
- TikTok önizlemesini telefonda doğrula.
- Diyalog yenilemesinden sonra koyu tema ve kırmızı silme diyaloğu görsel olarak kontrol edilmedi.
- Toast -> Snackbar, sheet animasyonu ve `VideoRangePicker`'ın `StickyDialogFrame` kullanması yapılmadı.
- Instagram için çerez desteği gerekli.
- Gerçek telefona kurulum (bu oturumda telefon bağlı değildi); güncel sürüm yalnızca emülatörde.
- Yuvadan fazla stickerlı paket kartı (`+N`) ekranda kontrol edilmedi.
- `CLAUDE.md` hâlâ takipsiz.
