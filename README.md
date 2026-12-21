# A

Samsung Good Lock ailesinin (Display Assistant, Sound Assistant, Camera Assistant, QuickStar, RegiStar, Theme Park, Home Up, Good Lock, Hex One Themer) yerine geçen **tek, ~1.3 MB'lık root uygulaması**. Material 3, siyah / beyaz, Nothing tarzı, kırmızı vurgu.

Samsung kodu içermez. Good Lock modüllerinin hangi sistem API'sini ve ayarı kullandığı çözümlendi, aynı API'ler A'nın kendi koduyla çağrılıyor. Samsung'a özel API'ler için A, kendi APK'sını `app_process` ile root olarak çalıştıran bir köprü (`RootMain`) kullanır: `SemSoundAssistantManager`, `SemWindowManager`, `CameraSettingProvider`.

> ⚠️ Samsung köprüsü özellikleri cihazda henüz test edilmedi. Hata çıkarsa ekrandaki kırmızı hata metnini issue olarak aç.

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

## Özellik tablosu

✅ = A'da var · 🟡 = kısmen · 🔒 = Samsung'un SystemUI / Launcher / Kamera eklentisine bağlı, root tek başına yetmez (LSPosed modülü gerekir)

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
| Monet sistem paleti (12 renk, 8 stil) | ✅ AOSP. One UI'da 🟡 |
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

## 🔒 özellikleri neden yok?

Bu özellikler Good Lock uygulamasının kendi içinde çalışmıyor. Samsung'un SystemUI'ına, One UI Home'una ve Kamera'sına **eklenti olarak** yükleniyorlar ve Samsung imzasıyla korunuyorlar. Root ile ayar yazmak bunlara yetmiyor. Yollar şunlar:

1. **Samsung modülünü yüklü tutup ayarlarını A'dan yönetmek.** İçe aktar bölümü bunun ilk adımı.
2. **Özellik başına LSPosed modülü.** SystemUI veya Kamera sınıflarına hook atılır. Her biri ayrı geliştirme ve cihazda test gerektiriyor.

## Build

`main`'e her push → GitHub Actions → `assembleRelease` (R8 + kaynak küçültme) → Releases.
