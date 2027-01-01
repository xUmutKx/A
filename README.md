<div align="center">

# A •

**Samsung Good Lock ailesinin yerine tek root uygulaması**

~2 MB · Material 3 · AMOLED siyah / beyaz · Nothing tarzı · İngilizce + Türkçe

[**⬇ Son sürümü indir**](../../releases/latest)

<img src="docs/screenshots/home.png" width="300" alt="Ana ekran">

</div>

Good Lock, Display / Sound / Camera Assistant, QuickStar, RegiStar, Theme Park, Home Up, MultiStar, NavStar, Guardians, Routines+, Hex One Themer ve OneUIX'in işlerini tek yerde toplar. Samsung kodu içermez; aynı sistem API'leri ve ayarları A'nın kendi koduyla çağrılır.

> ⚠️ Özelliklerin çoğu cihazda tek tek doğrulanmadı. Çalışmayan bir şey görürsen uygulamadaki **Kendini test et** çıktısıyla issue aç.

## Ekran görüntüleri

<table>
<tr>
<td width="33%" align="center"><img src="docs/screenshots/material-you.png" alt="Material You · hazır temalar"><br><sub>Material You · hazır temalar</sub></td>
<td width="33%" align="center"><img src="docs/screenshots/hex-icons.png" alt="Hex Themer · panel ikonları"><br><sub>Hex Themer · panel ikonları</sub></td>
<td width="33%" align="center"><img src="docs/screenshots/quickstar.png" alt="QuickStar · durum çubuğu"><br><sub>QuickStar · durum çubuğu</sub></td>
</tr>
<tr>
<td width="33%" align="center"><img src="docs/screenshots/sound.png" alt="Sound · adım ve ekolayzır"><br><sub>Sound · adım ve ekolayzır</sub></td>
<td width="33%" align="center"><img src="docs/screenshots/notifications.png" alt="Uygulama başına bildirim gruplama"><br><sub>Uygulama başına bildirim gruplama</sub></td>
<td width="33%" align="center"><img src="docs/screenshots/import.png" alt="Samsung ayarlarını içe aktar"><br><sub>Samsung ayarlarını içe aktar</sub></td>
</tr>
</table>

**Her ayarın canlı önizlemesi var** — satıra dokun, önce / sonra gör:

<table>
<tr>
<td width="33%" align="center"><img src="docs/screenshots/preview-multisound.png" alt="Multi sound"><br><sub>Multi sound</sub></td>
<td width="33%" align="center"><img src="docs/screenshots/preview-power-key.png" alt="Güç tuşuyla arama kapatma"><br><sub>Güç tuşuyla arama kapatma</sub></td>
<td width="33%" align="center"><img src="docs/screenshots/preview-gesture-bar.png" alt="Hareket çubuğu"><br><sub>Hareket çubuğu</sub></td>
</tr>
</table>

<sub>Görüntüler Galaxy S23 (SM-S911B, Android 16) üzerinden; bazı ekranlar sonraki sürümlerde biraz değişmiş olabilir.</sub>

## Özellikler

| Bölüm | Neler yapar |
|---|---|
| **İçe aktar** | Good Lock modüllerinin ayarlarını okur, yedekler, A'ya uygular; ikon paketlerini gösterir |
| **Display** | Hz, DPI, çözünürlük, ekran perdesi, ekstra karartma, zaman aşımı, animasyon hızı |
| **Uygulama kuralları** | Uygulama başına Hz, ses, parlaklık, zaman aşımı, açık tutma |
| **App volume** | Her uygulamaya ayrı ses (Samsung) |
| **Sound** | Ses adımları, ekolayzır, bas, surround, mono, denge, multi sound, tuşla müzik |
| **Camera** | Deklanşör sesi, HAL3, lens bilgisi, Samsung Kamera'nın gizli ayarları |
| **QuickStar** | Durum çubuğu ikonlarını gizleme, saniyeli saat, pil yüzdesi, ağ hızı, panel ayarları |
| **RegiStar** | Arkaya çift / üçlü dokunma, yan tuş, hareketler |
| **Theme** | Overlay yöneticisi, yazı boyutu, ikon editörü (konum, renk, kabartma / cam / gradyan / iki ton / gren), animasyonlu ikon, Theme Park + launcher ikon paketleri, launcher ikonu olmayan uygulamalar |
| **Material You** | 10 stil, hazır ve kayıtlı temalar, 3 renk (RGB/HEX), her rengi tek tek değiştirme, simsiyah, canlı önizleme |
| **Hex Themer** | Panel, ses, güç, kilit ekranı renkleri; hızlı panel ve sistem ikonları |
| **Home Up** | Uygulama dondurma, gezinme hareketleri, arka planı temizleme |
| **Battery** | Pil koruma, hızlı şarj, güç tasarrufu, pil bilgisi |
| **Guardians** | Isıl eşik, ısınınca kısıtlar, bellek modu ve temizleme |
| **MultiStar · NavStar** | Her uygulamada çoklu pencere, gezinme çubuğu, geri hareketi hassasiyeti |
| **Bildirim grupları** | Seçtiğin uygulamaların bildirimleri ayrı ayrı |
| **Ses paneli** | Kendi panelin: 2 çubuk + genişletme, 3 görünüm, RGB / parıltı kenar |
| **İkon · panel dizilimi** | Hızlı panel kutucukları ve durum çubuğu ikon sırası |
| **Kilit ekranı** | AOD, operatör adı, acil arama düğmesi |
| **Güç menüsü** | Düğme ekle, çıkar, sürükleyip sırala; Recovery / Download |
| **LSPosed** | One UI hook'ları (arama kaydı, video 3x/4x, FLAG_SECURE ve daha fazlası) |
| **Yedek · geri dön** | Sistem ayarlarının anlık görüntüsü |
| **Routines+** | Saat / uygulama / şarj tetikli makrolar, Samsung rutinlerini görüntüleme |
| **Kendini test et** | Her modülün durumunu raporlar |
| **Root Shell** | Ana ekranda sol üstteki **A**'ya basılı tut |

## Kurulum

1. [Releases](../../releases) → son `A-v*.apk` dosyasını kur.
2. Açılışta root iznini ver (Magisk / KernelSU / APatch).
3. Kurulum ekranında **Servisi aç** de. Erişilebilirlik servisi root ile otomatik açılır.
4. Good Lock modüllerin hâlâ yüklüyse **İçe aktar → Ayarları tara → Yedekle → A'ya aktar**.

## Root uyumluluğu

| Root türü | Durum | Not |
|---|---|---|
| **Magisk** (Zygisk açık/kapalı) | ✅ Tam | `resetprop` var, ses adımı ve kamera prop'ları çalışır |
| **KernelSU / KernelSU Next** | ✅ Tam | `resetprop` ksud ile gelir. A'ya root izni ver, "Umount modules" kapalı olsun |
| **APatch** | ✅ Tam | KernelSU ile aynı |
| **Systemless / soft root** (boot imajı yamalı, `/system` dokunulmaz) | ✅ Tam | A hiçbir şeyi `/system`'a yazmaz. Kalıcı ayarlar `/data/adb/service.d` içine yazılır |
| **Shizuku (ADB seviyesi)** | ❌ Şu an yok | `settings`, `wm`, `pm disable-user` ADB ile de çalışırdı ama `resetprop`, `/data/data` okuma ve içe aktarma çalışmaz. Shizuku desteği yol haritasında |
| Root yok | ❌ | Yalnızca ses seviyeleri, ekolayzır ve kamera bilgisi çalışır |

**One UI dışı cihazlar:** AOSP tabanlı ayarlar (Hz, DPI, ikon gizleme, Monet, overlay, hareketler) Pixel, Xiaomi ve OnePlus'ta da çalışır. "(Samsung)" etiketli anahtarlar yalnızca One UI'da etki eder.

<details>
<summary><b>Ayrıntılı karşılaştırma ve LSPosed hook listesi</b></summary>

✅ = A'da var · 🟡 = kısmen · 🔒 = Samsung eklentisine bağlı, root tek başına yetmez

### Display Assistant
| Özellik | A |
|---|---|
| Yenileme hızı (60/90/120/adaptif) | ✅ |
| Uygulama başına yenileme hızı (Standard refresh rate apps) | ✅ Uygulama kuralları |
| Uygulama başına ekran zaman aşımı | ✅ Uygulama kuralları |
| Ekranı açık tut / uygulama başına | ✅ |
| Parlaklık sınırı profili (uygulama başına) | ✅ Uygulama kuralları |
| Ekran perdesi (Screen curtain) | ✅ |
| Ekstra karartma + yoğunluk | ✅ |
| Uyarlanabilir parlaklık seçenekleri | ✅ aç/kapa, değişim hızı 1x/2x/4x (`darkening_rate_ratio`) |
| Yan tuşa çift basma aksiyonu | ✅ `SemWindowManager` tuş özelleştirme |
| Çözünürlük / DPI | ✅ (+ %75/%66/%50 hazır ayarlar) |
| Animasyon ölçekleri | ✅ |

### Sound Assistant
| Özellik | A |
|---|---|
| Ses akışları (medya, zil, bildirim, alarm, arama, sistem) | ✅ |
| Gelişmiş ses adımı | ✅ resetprop, açılışta otomatik |
| Ses tuşu yalnızca medya | ✅ |
| Ses tuşu ile müzik kontrolü (uzun bas = sonraki/önceki) | ✅ ekran açıkken |
| Ekolayzır + bas + surround + yükseltici | ✅ global |
| Mono ses, sol/sağ denge | ✅ |
| Uygulama başına ses (App volume) | ✅ `SemSoundAssistantManager.setApplicationVolume`, ayrı modül |
| Ses adımı aralığı (advanced volume step) | ✅ `setMediaVolumeInterval` |
| Multi sound | ✅ `setMultiSoundOn` |
| Navigasyonda medya sesini koru | ✅ `ignore_ducking` |
| Dual app sound, cihaz başına çıkış | 🟡 API bulundu, arayüz sırada |
| Özel titreşim desenleri, ses değiştirici, Bluetooth metronom | 🔒 |
| Özel ses paneli renkleri / Flex Volume UI | 🔒 SystemUI eklentisi |

### Camera Assistant
| Özellik | A |
|---|---|
| Deklanşör sesini kapat | ✅ |
| HAL3 / Camera2 bayrakları | ✅ |
| Kamera / lens bilgisi (seviye, MP, odak, OIS) | ✅ |
| Camera Assistant'ın 73 ayarı (Auto HDR, capture speed, quick tap shutter, camera timeout, lens switching, OIS, 24 MP, focus peaking, AF hızı, göstergeler…) | ✅ Samsung Kamera'nın `CameraSettingProvider`'ına root köprüsüyle doğrudan okunup yazılır |
| Pro mode preset oluşturma | 🟡 API bulundu (`command_preset_*`), arayüz sırada |

### QuickStar
| Özellik | A |
|---|---|
| Simple Indicator (23 ikon gizleme) | ✅ |
| Saat saniyesi, pil yüzdesi, ağ hızı | ✅ |
| Bildirim ayarları (açılır, ertele, geçmiş, nokta) | ✅ |
| Panel aç/kapat, SystemUI yenile | ✅ |
| Notification Multi-Window, panel renklendirme aç/kapa, 24 saat | ✅ |
| Panel renk düzenleyici, bulanıklık, buton düzeni, saat konumu | 🔒 SystemUI eklentisi |

### RegiStar
| Özellik | A |
|---|---|
| Back-Tap (çift / üçlü, hassasiyet, 13 aksiyon) | ✅ |
| Güç menüsü (recovery, bootloader, download, hızlı yeniden başlat) | ✅ |
| Hareketler (çift dokunma uyandır/kapat, kaldırınca uyandır, güç×2 kamera) | ✅ |
| Yan tuş uzun/çift basma | ✅ `SemWindowManager` |
| Force touch, ayarlar ana sayfa düzeni | 🔒 |

### Theme Park + Hex One Themer
| Özellik | A |
|---|---|
| Material You paleti (10 stil, ayrı modül) | ✅ One UI'da 🟡 |
| Overlay yöneticisi (tüm RRO'ları aç/kapat) | ✅ |
| Yazı boyutu, koyu/açık mod | ✅ |
| Tema APK'sı üretme (ikon, panel, klavye, Hex renk paketleri) | 🔒 Samsung Themes servisi |

### Home Up
| Özellik | A |
|---|---|
| Hareket gezinme / 3 tuş, ipucu çubuğu, tam ekran hareketleri | ✅ |
| Geri hareketi hassasiyeti (sol/sağ) | ✅ |
| Uygulama dondur / çöz, durdur, önbellek/veri sil | ✅ |
| Arka planı temizle, launcher'ı yenile | ✅ |
| Görev çubuğu fiziği, simge animasyonu, DIY ana ekran, klasör renkleri | 🔒 One UI Home eklentisi |

### Good Lock
| Özellik | A |
|---|---|
| Modül merkezi | ✅ ana ekran |
| Samsung ayarlarını içe aktar / yedekle / geri yükle | ✅ |
| Pil koruma, hızlı şarj, güç tasarrufu | ✅ ekstra |
| Root konsol | ✅ ekstra |


### LSPosed modülü (OneUIX tarzı)
A aynı zamanda bir LSPosed modülü (Xposed API 82). LSPosed Manager → Modüller → **A** → kapsam: *Sistem çerçevesi, Sistem UI, Ayarlar*. Hook'lar A içindeki **LSPosed** ekranından açılıp kapanır. Hedef sınıflar [OneUIX](https://github.com/SoClear/OneUIX)'ten incelendi, kod A'ya özgü.

| Grup | Hook |
|---|---|
| Sistem | 72 saatte bir PIN sormayı kapat · “Açık tut” sınırı · şarjdan çıkınca ekranı açma · FCM ağ sınırı · FLAG_SECURE / ekran görüntüsü kısıtı · tüm bildirim kategorileri kapatılabilir · tüm döndürme açıları |
| SystemUI | kilit ekranı acil arama butonunu gizle · ekran görüntüsü sesi · bildirim gruplamayı kapat · bildirimleri hep genişlet · düşük pilde fener |
| Ayarlar | En yüksek yenileme hızını zorla · her font · daha fazla pil bilgisi · dış mekan modu · telefon durumu “Resmi” · Wi‑Fi bağlantı hızı |
| SystemUI (ek) | Cihaz kontrolü / Smart View kutucuğunu gizle · veri kullanımı çubuğunu gizle · yüksek parlaklık uyarısı · durum çubuğuna çift dokun = uyku · kilit ekranında durum çubuğu · özel operatör adı · AOD durum çubuğu · AOD parlaklık sınırı |
| Sistem (ek) | Uygulama yönlendirme engelleme (One UI 7+) |
| Uygulamalar | Dual Messenger'da tüm uygulamalar · Tema denemeleri bitmesin · Samsung Notes tüm AI özellikleri |

| SystemUI (durum çubuğu/QS/AOD) | üste hizala · yan boşluk · pil simgesi boyutu · % işaretini gizle · pil yazısı · saniyeli saat · saat boyutu/biçimi · Güvenli Klasör simgesini gizle · Bluetooth simgesi · bildirim simgesi sayısı · renkli bildirim simgeleri · ağ hızı · 5G kutucuğu · kutucuk bölümü hep açık · ses silici banner · AOD sadece duvar kâğıdı / şarj bilgisi / ay takvimi · medya etkinliğini gizle |
| Uygulamalar (ek) | Mesajlar RCS + spam/engelleme · Dosyalarım güncelleme düzeltmesi · NFC kart filtresi · Hava durumu Çin sağlayıcı · Takvim tatilleri · diğer cihazlarda arama/SMS · SketchBook filigranı · S Pen çeviri Google · Galeri tüm ayarlar / Studio gizle · Samsung Internet hızlar, ülke kodu, özel sekme · Galaxy Wearable bölge/Wear OS |

> Hepsi OneUIX'in hedef sınıf adlarından yazıldı ve **cihazda test edilmedi**; One UI sürümüne göre bazıları çalışmayabilir (LSPosed günlüğünde `A[...]` satırları hangisinin başarısız olduğunu gösterir).
| Launcher + DexKit | kısayol rozeti · Tümünü kapat · uygulama araması · dock alt boşluğu · Kamera gizli menüler / sıcaklık kısıtı · Health Monitor ülke · Samsung Health Keşfet · fotoğraf düzenleme filigranı · Smart Manager CN resmi durum |

> DexKit ile hedefler uygulama sürümüne göre bulunup önbelleğe alınır; `libdexkit.so` yalnızca arm64.
> Arama, Galaxy Store, Video ve Bixby hook'ları aşağıdaki DexKit bölümünde. Henüz yok: Launcher'da son uygulamalarda bellek ve 3 satırlı ızgara · QS çubuk gizleme / hızlı QS sayısı / ses-parlaklık çubuğu · Galeri'de paylaşılan albümleri gizleme · eSIM adaptör düzeltmesi.

### Thermal Guardian · Memory Guardian
| Özellik | A |
|---|---|
| Isıl eşik (±°C) | ✅ `SemDeviceHealthManager.setThermalThrottlingDelta` |
| Isınınca CPU / parlaklık / 60 Hz / 5G kısıtı | ✅ `SdhmsSDK.setThermalControlFlag` (bit 1/2/4/8) |
| Canlı sıcaklık | ✅ |
| Bellek modu (Varsayılan / Hızlı geçiş / Ön plan hızlandır) | ✅ Chimera sağlayıcısı (`MODE`) |
| Şimdi temizle, bellek durumu | ✅ |

### MultiStar · NavStar
| Özellik | A |
|---|---|
| Tüm uygulamalarda çoklu pencere, açılır pencere, UDC doldurma | ✅ |
| MultiStar'ın 12 açık/kapalı ayarı (multi focus, letterbox, tam ekranı zorla, otomatik gizleme…) | 🟡 MultiStar'ın kendi JSON deposuna yazılır, eklenti yüklüyken etkili |
| Gezinme / durum çubuğunu gizle (`policy_control`), geri hareketi hassasiyeti | ✅ |
| EdgeLighting+, Pentastic, KeysCafe, ClockFace | 🔒 SystemUI / klavye eklentisi olarak çalışıyorlar |

### Routines+
| Özellik | A |
|---|---|
| Rutin: saat / uygulama açılınca / şarja takılınca-çıkınca / açılışta | ✅ Samsung Rutinler gerekmez |
| Dokunma makrosu (tap, swipe, wait, key, text, open) | ✅ |
| Hazır aksiyonlar (Hz, güç tasarrufu, koyu mod, sessiz, ekran görüntüsü…) | ✅ |
| S Pen air action, Now Brief kartları | 🔒 Samsung Rutinler / S Pen servisine bağlı |

### Özelleştirme, bildirimler ve güvenlik
| Özellik | A |
|---|---|
| Bildirim gruplamayı **uygulama başına** kapatma (varsayılan: hepsi gruplu) | ✅ LSPosed |
| İkon düzeni: hızlı ayar kutucukları · durum çubuğu ikon sırası | ✅ / LSPosed |
| Güç menüsü: A menüsü ve Samsung menüsünde ekle / çıkar / sırala | ✅ / LSPosed |
| A'nın kendi ses paneli (görünüm, RGB kenar, konum, boyut, renk) | ✅ erişilebilirlik servisi |
| Kilit ekranı ayarları · Hex renkleri (fabricated overlay, Android 14+) | 🟡 One UI renklerin yalnızca bir kısmını buradan alır |
| OneUIX'te açık ayarları görüp A'ya aktarma | 🟡 aktardıktan sonra OneUIX'i kapat |
| Samsung Rutinler'deki rutinleri görme | 🟡 salt okunur |
| Panel renkleri (hızlı panel, ses paneli, bildirim); telefonda olmayan renk atlanır | 🟡 fabricated overlay |
| Yalnızca pil simgesi · şarj / güç tasarrufu işaretini gizleme | ✅ / LSPosed |
| Samsung Telefon'da arama kaydı düğmesi | LSPosed (kapsamda Telefon uygulamalarını işaretle) |
| A'da açılan özelliği OneUIX'te kapatma (ilk hali `/sdcard/A/oneuix-preference.bak.json`) | ✅ |
| Seçilebilir uygulama ikonu + ikon düzenleyici (renk / resim, ana ekrana kısayol) | ✅ |

**Bir ayar geri kapanmazsa:** riskli ayarlar (gezinme çubuğunu gizleme, çözünürlük, DPI) 15 sn içinde onaylanmazsa kendiliğinden geri döner. Ayrıca ana ekrandaki **Kurtar** kutucuğu veya hızlı ayarlardaki **A Fix** kutucuğu çubukları, çözünürlüğü, gizli ikonları ve Hex renklerini sıfırlar. Root terminalinden: `settings delete global policy_control`.

LSPosed hook'ları değiştirdikten sonra LSPosed ekranındaki **One UI'ı yenile** düğmesini kullan.

> ⚠️ Bu bölümdeki özellikler yalnızca derlendi, cihazda test edilmedi.

### Açıklama ve önizleme
Her ayarın altında ne işe yaradığı yazar. Satıra dokununca o ayara özel, önce/sonra canlandıran bir telefon önizlemesi ve anahtar açılır. Ana ekrandaki arama kutusu 230 ayarın tamamında (başlık + açıklama, TR/EN) arar ve sonuca dokununca doğrudan o ayarı açar.

### Yedek · geri dönüş
- A ilk açıldığında, hiçbir şey değiştirmeden önce tüm `system / secure / global` ayarlarını `/sdcard/A/snapshots/0-ilk-durum` içine kaydeder.
- **Yedek · geri dön** ekranından istediğin an yeni yedek alırsın. Bir yedeğe dokununca o andaki değerler geri yazılır.
- Good Lock uygulamalarının kendi verileri `/sdcard/A/samsung` altına yedeklenir ve geri yüklenebilir.

### Android 17 (API 37) gerektiren Samsung APK'ları
Navillera (NavStar), Pentastic, MultiStar, KeysCafe ve ClockFace'in son sürümleri yalnızca Android 17'ye kuruluyor. A bu APK'ları değiştirip yeniden imzalamıyor, çünkü Samsung imzası olmadan eklenti olarak yüklenmiyorlar. Bunun yerine özellikleri A'nın içinde, Android 8+ üzerinde sunuyor.

## 🔒 özellikleri neden yok?

Bu özellikler Good Lock uygulamasının kendi içinde çalışmıyor. Samsung'un SystemUI'ına, One UI Home'una ve Kamera'sına **eklenti olarak** yükleniyorlar ve Samsung imzasıyla korunuyorlar. Root ile ayar yazmak bunlara yetmiyor. Yollar şunlar:

1. **Samsung modülünü yüklü tutup ayarlarını A'dan yönetmek.** İçe aktar bölümü bunun ilk adımı.
2. **Özellik başına LSPosed modülü.** SystemUI veya Kamera sınıflarına hook atılır. Her biri ayrı geliştirme ve cihazda test gerektiriyor.

## İkon editörü (Theme Park + Hex One Themer tarzı)
- Import → Tema/ikon paketi → bir ikona dokun: galeriden (PNG/WebP/GIF), ikon paketinden, videodan hareketli ikon; şekil (daire, squircle, altıgen, kalkan…), plaka rengi/gradyan, çerçeve, 3B derinlik, boyut, hareket efekti.
- Sistem ikonları (durum çubuğu `stat_sys_*`, Ayarlar `sec_ic_settings_*`) kaynak adıyla değiştirilir; sistem bölümüne yazılmaz, LSPosed hook ile (soft-root uyumlu).
- Samsung modüllerini kaldırmadan önce: "Şu anki ikonları A'ya al" + "Tam yedek".

## DexKit hook'ları (LSPosed)
Arama kaydı (+ menüde seçeneği), son aramalarda konum, video 3x/4x, Galaxy Store reklam/sekme, Bixby uyandırma sözü ve cihazda işleme. Kapsamda ilgili uygulamaları işaretleyip yeniden başlat.

</details>

## Samsung modüllerini silmeden önce

**Silmeden önce:** A, Theme Park silinirse ikonları önce kendine alır; saat konumunu ve gizli ikonları korur. Home Up ve LockStar'ın ana ekran, klasör, son uygulamalar ve kilit ekranı düzenini A yapamaz; silinince o düzen gider. Bir şey bozulursa: **İçe aktar → Onarım**. Yedekler `/sdcard/A/samsung` ve `/sdcard/A/snapshots` içinde.

## Güvenlik

Riskli ayarlar 15 sn içinde onaylanmazsa geri döner. Ana ekrandaki **Kurtar** kutucuğu çubukları, çözünürlüğü, gizli ikonları ve renkleri sıfırlar. İlk açılışta sistem ayarlarının yedeği `/sdcard/A/snapshots` içine alınır. `/system`'a hiçbir şey yazılmaz.

## Build

`main`'e her push → GitHub Actions → `assembleRelease` → **Releases**.

## Teşekkür

[OneUIX](https://github.com/SoClear/OneUIX) (hook hedefleri), [material-color-utilities](https://github.com/material-foundation/material-color-utilities) (Apache 2.0, renk hesapları), ColorBlendr (özellik fikirleri), [DexKit](https://github.com/LuckyPray/DexKit).
