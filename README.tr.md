<div align="center">

# GaleriReels

**Telefonundaki galeri videolarını Reels gibi kaydırarak izle — istemediklerini izlerken temizle.**

[![Son sürüm](https://img.shields.io/github/v/release/Celtikarda/GaleriReels?style=for-the-badge&label=S%C3%BCr%C3%BCm&color=e85d3f)](https://github.com/Celtikarda/GaleriReels/releases/latest)
[![Toplam indirme](https://img.shields.io/github/downloads/Celtikarda/GaleriReels/total?style=for-the-badge&label=%C4%B0ndirme&color=2b7fff)](https://github.com/Celtikarda/GaleriReels/releases)
[![Lisans](https://img.shields.io/github/license/Celtikarda/GaleriReels?style=for-the-badge&label=Lisans&color=2da44e)](LICENSE)
![Android](https://img.shields.io/badge/Android-8.0%2B-3ddc84?style=for-the-badge&logo=android&logoColor=white)

**[APK İndir](https://github.com/Celtikarda/GaleriReels/releases/latest)** · **🇹🇷 Türkçe** · [🇬🇧 English](README.md) · [Değişiklikler](CHANGELOG.md) · [Sorun Bildir](../../issues)

<br>

<p>
  <img src="docs/ekran/ana-ekran.jpg" width="19%" alt="Ana ekran">
  <img src="docs/ekran/en-cok-sarilanlar.jpg" width="19%" alt="En çok izlenenler">
  <img src="docs/ekran/oynatici.jpg" width="19%" alt="Oynatıcı">
  <img src="docs/ekran/listeler.jpg" width="19%" alt="Listeler">
  <img src="docs/ekran/temizlik.jpg" width="19%" alt="Temizlik modu">
</p>

<sub>Ekran görüntülerindeki videolar Mixkit'in ücretsiz stok videolarıdır.</sub>

</div>

---

Telefonumda yüzlerce video birikmişti ve çoğuna bir daha hiç bakmıyordum. **GaleriReels**, galerideki videoları Reels gibi alt alta kaydırarak izletiyor; izlerken istemediklerini silmeyi de kolaylaştırıyor.

## Öne çıkanlar

- **Tam ekran akış:** Videoları, fotoğrafları ya da ikisini birden klasör klasör veya ay ay kaydırarak izle.
- **Film makarası oynatıcı:** Üstte kaçıncı videoda olduğun (`0214 / 1284`), altta çekim tarihi ve izlenme sayısı; sürükleyince önizleme kareli parçalı ilerleme çubuğu.
- **Oynatma araçları:** Kenara basılı tutunca 2x hız, yatay tam ekran, kaldığın yerden devam, kare kare ilerleme, A-B tekrarı, kırpma, uyku zamanlayıcısı ve küçük pencere.
- **Ses:** Kısık videolarda %200'e kadar ses artırma ve otomatik ses dengeleme.
- **Akıllı Temizlik (Android 11+):** Hiç izlemediğin büyük videolar önce gelir; sola kaydırıp işaretle, sonda tek seferde sil. Kopya videoları, 3 saniyeden kısa klipleri, ekran görüntülerini, WhatsApp medyalarını ve bulanık fotoğrafları bulur. Beğendiklerin temizliğe hiç düşmez; silinenler 30 gün çöp kutusunda kalır.
- **Listeler, arama ve özetler:** Kendi oynatma listelerin, dosya/klasör/yıl araması, PIN/parmak iziyle klasör gizleme, günlük 10 karelik makara ve aylık izleme özeti.
- **Her videoyu açar:** Telefonun donanımının açamadığı 1440p/4K ya da AV1 videolar otomatik olarak **libVLC** ile oynar.
- **Diller:** Türkçe ve İngilizce.

## İndirme ve kurulum

APK'yı **[Releases](https://github.com/Celtikarda/GaleriReels/releases/latest)** sayfasından indirip kurabilirsin. Önceki sürümün üstüne kurulur, veriler silinmez.

| APK | Hangi telefon? |
|---|---|
| **`arm64-v8a`** | Çoğu modern Android telefon *(önce bunu dene)* |
| **`armeabi-v7a`** | Eski ya da 32-bit cihazlar |

- **Gereksinim:** Android 8.0 ve üstü *(Temizlik, silme modu ve 30 günlük çöp kutusu Android 11+).*
- **Gizlilik:** Beğeniler, izlenme sayıları ve listeler yalnızca telefonda, seçtiğin klasörde tutulur. İnternete sadece yeni sürüm kontrolü için GitHub'a bağlanır; Ayarlar'dan kapatılabilir.

<details>
<summary><strong>Test cihazı, donanım notları ve sırada ne var</strong></summary>

<br>

- **Denenen cihaz:** vivo V50 Lite 4G (`V2441`, Snapdragon 685, 8 GB RAM, 120 Hz AMOLED, Android 15). Akıcılık her sürümde release build ile bu telefonda ölçülür. 1080p üstü veya AV1 videolar bu işlemcide otomatik olarak libVLC'ye geçip sorunsuz oynar; daha güçlü telefonlarda doğrudan donanımla açılır.
- **iPhone sürümü:** Şimdilik planlanmıyor (Apple'ın yıllık geliştirici ücreti ve kodun büyük kısmının yeniden yazılması gerektiği için).
- **Teknolojiler:** Kotlin, Jetpack Compose, Media3 ExoPlayer, libVLC, Coil. [Claude Code](https://claude.com/claude-code) ile geliştirildi. Derleme notları: [GELISTIRME.md](GELISTIRME.md).

</details>

---

[GPL-3.0](LICENSE) lisansı ile yayınlanır.
