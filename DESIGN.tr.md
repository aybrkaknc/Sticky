# Sticky tasarım temeli

[English version / İngilizce sürüm](DESIGN.md)

Sticky'nin nasıl göründüğünü ve davrandığını sabitleyen tek sayfa. Bir ekran bu sayfada olmayan bir şeye ihtiyaç duyarsa önce kit genişletilir, sonra ekran yazılır.

Koddaki kaynaklar: `ui/kit/StickyKit.kt` (tokenlar), `ui/kit/StickyType.kt` (yazı), `ui/theme/` (renk şemaları), `ui/components/` (bileşenler).

## 1. İlkeler

1. **Form değil, sticker.** Uygulama sticker üretir, arayüz de bir sticker gibi görünür: sert kenar, düz renk. Buton, kart ve diyaloglarda gölge yok; snackbar, metin kutusu ve sticker başlıklar (diyalog içindekiler dahil) sert ofset gölgesini korur. Yumuşak yükselti, gradyan ve bulanıklık yok.
2. **İki temada tek görünüm.** Her token temadan çözülür. Bir ekran, arayüz için siyah, beyaz ya da hex değeri sabit yazmaz.
3. **Önce görsel.** Kullanıcının bir görsel üzerinde çalıştığı yerlerde (editörler) arayüz geri çekilir: koyu tuval, küçük kontroller, büyük içerik.
4. **Az adım, sürpriz yok.** Ekran başına tek ana eylem, geri alınabilir eylemler hemen çalışır, yıkıcı eylemler bir kez sorar.
5. **Her zaman iki dil.** Her kullanıcı metni hem `values/strings.xml` hem `values-tr/strings.xml` içinde bulunur. Yerleşimler uzun metne dayanmalıdır.

## 2. Renk

| Rol | Açık | Koyu | Kullanım |
| --- | --- | --- | --- |
| Arka plan / yüzey | `#FFFBFF` | `#121014` | Ekran |
| Yüzey kabı | `#F9F1EA` | `#1C1A1E` | Kartlar, metin kutuları, ayar grupları |
| Yüksek yüzey kabı | `#F3EBE4` | `#26242A` | İkincil butonlar, sayfalar |
| Amber (`StickyKit.Amber`) | `#FFB872` | `#FFB872` | Birincil buton dolgusu, başlık. İki temada aynı |
| Primary | `#8B5000` | `#FFB872` | Marka rengi gereken yazı ve simgeler (bölüm başlıkları) |
| On surface | `#201B16` | `#EBE0D9` | Gövde metni |
| Mürekkep (`StickyKit.ink`) | siyah | `#2C2831` | Kenarlıklar |
| Gölge (`StickyKit.shadow`) | siyah | amber `#FFB872` | Snackbar, metin kutusu ve başlıklardaki ofset gölgeler (buton, kart ve diyalog panellerinde yok). Sticker başlık koyuda `DeepAmber` `#6A3C00` kullanır |

Kurallar:

- Arayüz renkleri `MaterialTheme.colorScheme` ya da `StickyKit` üzerinden gelir. Sabit `Color.Black`, `Color.White` ve hex değerleri yalnızca görsel üstü katmanlarda (karartma, fotoğraf üstü etiketler) ve editör paletinde kullanılabilir.
- Editörler `EditorColors` kullanır (her zaman koyu). Oraya yeni gri eklenmez, `EditorColors` genişletilir.
- Dolgu üstündeki metin: amber üstünde siyah, nötr dolguda `onSurface`. Özel dolgu, parlaklığa göre siyah ya da beyaz seçer (`StickyButton` bunu yapar).
- Hata ve uyarı renkleri `colorScheme.error` ve `tertiary` üzerinden gelir. Yeni kırmızı icat edilmez.
- Dinamik (duvar kâğıdı) tema yok. Marka rengi sabit kalmalı.

## 3. Şekil, kenarlık, gölge

| Token | Değer | Kullanım |
| --- | --- | --- |
| `Border` | 3 dp | Butonlar, kartlar |
| `Shadow` | 5 dp | Snackbar ofseti |
| `TileBorder` | 2 dp | Metin kutuları, ayar grupları, küçük kutucuklar |
| `TileShadow` | 3 dp | Metin kutusu ofseti |
| `PRESS_SCALE` | 0.97 | Buton ve kartlarda basış geri bildirimi |

- Kenarlıklı her şeyin köşeleri keskindir.
- Yuvarlak köşe şunlarda serbesttir: kart içindeki görsel küçük resimleri, görsel üstündeki karartma ve çipler, Material'dan gelen sayfa ve diyaloglar, dairesel ilerleme ve avatarlar.
- Kenarlıklı bir kontrole basınca kontrol `PRESS_SCALE` oranına küçülür (`PRESS_MS` 120) ve haptic verir. Kartlar, ekran değişmeden basışın bitmesi için tıklamayı ayrıca `RELEASE_MS` 190 ms tutar. Butonlar ve ikon butonlar anında tetiklenir. Yeni kenarlıklı kontroller `StickyButton` ya da `StickyCard` kullanır.
- Kartta seçili durum: `primaryContainer` dolgusu. Kalın kenarlık asla.

## 4. Tipografi

Yazı tipi: Poppins. Başlıklar için üç kit stilini, gövde için Material ölçeğini kullan.

| Stil | Boyut | Kullanım |
| --- | --- | --- |
| `StickyType.B1` | 28 sp kalın | Ekran başlığı |
| `StickyType.B2` | 20 sp yarı kalın | Kart ya da bölüm başlığı |
| `StickyType.B3` | 16 sp yarı kalın | Giriş başlığı, alan etiketi |
| `bodyLarge` / `bodyMedium` | 16 / 14 sp | Gövde, açıklamalar |
| `bodySmall`, `labelSmall` | 12 / 11 sp | Sayılar, ipuçları. İzin verilen en küçük boyut 11 sp |

- Butonlar: büyük harf, 16 sp, harf aralığı 2 sp. Erişilebilirlik etiketi özgün harf durumunu korur.
- Başlık ailesi, seviye başına bir tane: B1 `StickerTitle` (amber dolgu, siyah kontur, temaya bağlı gölge; ana sayfa ve paket ekranı, ayrıca B2 boyutunda diyalog başlıkları; ana sayfa başlığı küçük harfli ve yıldız rozetlidir; rozetin siyah konturu ince, 1.5dp'dir; `StickerTitle(ripple = true)` (ana sayfa ve paket ekranı) dokunuşu, dokunulan noktadan yayılan ve yalnızca harflerin ile yıldızın içinde görünen 1500 ms'lik açık-koyu halkalı su dalgasına çevirir), B2 `StickerLabel` (kenarlıklı, gölgeli amber etiket; ayar grup başlıkları; g, p, y gibi aşağı inen harfler kenarlığın içinde kalsın diye dikey boşluğu `Border` kadardır), B3 `StickerMark` (yazının önünde küçük amber kare; `StickyTextField` etiketleri). Ayar giriş başlıkları, kart başlıkları ve diğer ekran başlıkları düz kalır.
- Paket kartı: iki satır, yayıncı satırı yok. Birinci satır eğik tepsi simgesi ve sticker tarzı addır. İkinci satır en fazla yedi yuvalı bir fandır (kenarlık 1.5dp, boşlar kesikli) (paketin ilk stickerları, kalanı kesikli boş yuva; dar kartlarda daha az, üçten aşağı değil). Fan, satırı sağa yaslı, eğimsiz amber artı kutusundan 12dp önceye kadar dolduracak kadar üst üste biner. Paket yuvadan fazla sticker içerince artı kutusu `+N` yazar. Karta basınca dokunulan noktadan yalnızca artı kutusunun içine su dalgası (açık ve koyu halkalar, 900 ms) yayılır; bırakınca kutu çeyrek dönüşle yaylanıp fırlar (520 ms, tepe 1.25).
- Ekranda `fontSize` verilmez. Bir stil seç. Hiçbiri uymuyorsa kite yeni stil ekle.

## 5. Boşluk

Ölçek: **4, 8, 12, 16, 24 dp.** Ekran kenar boşluğu 16 dp. Kart içi aralık 8-12 dp. Kartlar arası 10 dp (mevcut, korunur). Alt eylem çubuğu kenardan 16 dp uzaktadır.

Kodda bugün ölçek dışı değerler (6, 10, 14, 22 dp) var. Olduğu yerde tolere edilir, yenisi eklenmez.

## 6. Bileşenler

Önce kit bileşenini kullan.

| İhtiyaç | Bileşen | Not |
| --- | --- | --- |
| Ana ya da ikincil eylem | `StickyButton` (sessiz olan için `secondary = true`) | Bölüm başına tek amber buton |
| Ekranın ana eylemi | `BottomActionBar` | Sabit, aynı etiket stili |
| Kart | `StickyCard`, `PackCard` | Uzun basış bağlam menüsünü açar |
| Metin girişi | `StickyTextField` | Etiket üstte, sınıra yaklaşınca sayaç |
| Ayarlar | `SettingsGroup`, `SettingsEntry`, `SwitchSettingsEntry`, `EnumSelectorSettingsEntry` | |
| Üst çubuk | `StickyTopBar` | Sol üstte geri, en fazla iki eylem, nadirler taşma menüsünde |
| Menü satırı | `StickyMenuItem` | Her zaman simge ve metin |
| Onay | `ConfirmationDialog` | Başlık, tek soru, fiille biten buton |
| Diyalog | `StickyDialog` | Düz, kenarlıklı panel: eğik rozet (amber, `danger` ise kırmızı), sticker başlık, gövde, ardından `DialogButton`lar. Onay en sonda, sağda durur |
| Sınır ya da kural mesajı | Bilgi rozetli `StickyDialog` | Sınırı ve mevcut değeri söyler, tek Tamam butonu (paket boyutu: 3 ile 30 çıkartma) |
| Alt sayfa | `StickySheet` (uzunlar için `fullHeight`) | |
| İlerleme çubuğu | `StickyProgress` | Null ilerleme bir blok kaydırır |
| Editörde araç butonu | `ToolBarButton` | |
| Boş durum | simge, tek cümle ve ekranın ana eylemi | Ortalı |

Kitte ayrıca: `StickyTextButton` (sessiz satır içi eylem), `DialogButton` (diyalog eylemi; `danger` kırmızı yapar), `StickyDialog` / `StickyDialogFrame`, `StickySheet`, `StickyProgress`. Dairesel ilerleme stok kalır.

## 7. Etkileşim ve UX kalıpları

- **Gezinme:** tek aktivite, compose-destinations. Geri her zaman sol üstte. Sistem geri tuşu önce seçim modunu kapatır.
- **Ana sayfa sekmeleri:** Sticker ve GIF yan yana hem buton hem pager sayfası olarak durur. Kaydırma ya da dokunma sekmeyi değiştirir. Seçim hatırlanır (`PackPreferences.gifTab`). Alt eylem sekmeyi izler ("New pack" ya da "New GIF pack").
- **Seçim modu:** uzun basış menüyü açar (düzenle, seç, sil). Seçim üst çubuğu sayı ve silme ile değiştirir, kaydırmayı kapatır.
- **Yıkıcı eylemler:** her zaman `ConfirmationDialog`, soruda öğe sayısı ile. Geri alınabilir eylemler (editör adımları) diyalog istemez, geri al ve yinele sunar.
- **İlerleme:** yarım saniyeyi aşan iş, ilerlemeyi yerinde gösterir. Çıkış yolu olmadan ekranı kilitleme.
- **Hatalar:** neyin başarısız olduğunu ve ne yapılacağını söyle. Stack trace ve ham istisna metni yok. Bir eylemi engelleyen sınır (paket boyutu) snackbar değil, sınırı ve mevcut değeri söyleyen bir `StickyDialog` açar.
- **Editörler:** koyu tuval, araçlar alt çubukta, parametreler panelde, seçimler sayfalarda. Kaydedilmemiş işle çıkınca taslak saklanır.
- **Geri bildirim:** kenarlıklı kontrollerde basış küçülmesi, toast yalnızca kullanıcının ekranda göremediği sonuçlar için.

## 8. Hareket

Kısa ve mekanik. Basış küçülmesi 120 ms ve haptic dokunuş (`PressHaptic`). Buton dolgu ve yazı renkleri 150 ms'de geçer. Kartlar tıklamayı 190 ms geciktirir, butonlar geciktirmez. Ekranlar sağdan kayarak ve solarak girer, 280 ms (`NAV_MS`). Diyaloglar solarak ve büyüyerek girer, 160 ms. Listeler `animateItem`, görseller çapraz geçiş (Glide) kullanır. Pager ve sayfa hareketi Material varsayılanlarını kullanır. Süs animasyonu yok.

## 9. Erişilebilirlik, dil ve metin

- Dokunma hedefi en az 48 dp. Metin kontrastı en az 4,5:1. İki temada da kontrol et.
- Eylem yapan her simgenin `contentDescription` değeri olur. Süs simgelerinde `null`.
- Başlık ve etiketlerde cümle düzeni. Butonlar fiille başlar. Etiketlerde nokta yok, açıklamalarda nokta var.
- Türkçe metin doğru karakterlerle yazılır (ç, ğ, ı, ö, ş, ü). EN ve TR aynı değişiklikte eşit tutulur.
- Her ekran birleştirmeden önce açık, koyu, İngilizce ve Türkçe ile denenir.

## 10. Taşıma durumu

Bitti: `StickyDialog` (özel yerleşim için `StickyDialogFrame`), `StickyTextButton`, `StickySheet`, tüm metin girişleri için `StickyTextField`, tüm çubuk ilerlemeler için `StickyProgress`, editörlerde kompakt `StickyButton`.

Kalanlar:

1. **Editör yuvarlaklığı.** Editörlerde yaklaşık 70 `RoundedCornerShape` kullanımı. Her biri için karar ver: karartma ve çiplerde kalsın, kutucuk ve araç butonlarında keskin olsun.
2. **Boşluk ve yazı sabitleri.** Ölçek dışı dp ve ham `fontSize` değerlerini, dosyaya dokunulduğunda ölçek ve stillerle değiştir. Toplu değişiklik yok.
3. **Ekran görüntüsü testleri.** `Screenshots.kt` Ana sayfa, GIF sekmesi, Yeni paket, Ayarlar, tema diyaloğu, paket menüsü, silme diyaloğu ve sticker'lı paketi açık ve koyu temada, iki dilde kapsıyor. Editörleri ekle.
4. **Kalan geri bildirim ve sayfalar.** Hâlâ kullanılan toast'ları `StickySnackbar`a taşı, sayfalara açılış ve kapanış animasyonu ekle, `VideoRangePicker` `StickyDialogFrame` kullansın.
5. **Düz kontrol kontrolü.** Buton, kart ve diyaloglardan gölge kalktı. Her ekrana bir kez açık temada ve Türkçe'de, kırmızı silme diyaloğuna koyu temada bak.
