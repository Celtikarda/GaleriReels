# GaleriReels

[🇬🇧 English](README.md)

Telefonumda yüzlerce video birikmişti ve çoğuna bir daha hiç bakmıyordum. GaleriReels galerideki
videoları Reels gibi alt alta kaydırarak izletiyor. Bu sırada istemediklerini silmek de kolaylaşıyor.

Android 8.0 ve üstü, 64-bit telefonlarda çalışır. Temizlik, silme modu ve çöp kutusu Android 11 ve
üstünde var, çünkü Android çöp kutusunu 11. sürümde getirdi. APK'yı [Releases](../../releases) sayfasından
indirebilirsin. Önceki sürümün üstüne kurulur, veriler silinmez.

<p>
  <img src="docs/ekran/ana-ekran.jpg" width="19%" alt="Ana ekran">
  <img src="docs/ekran/en-cok-sarilanlar.jpg" width="19%" alt="En çok izlenenler">
  <img src="docs/ekran/oynatici.jpg" width="19%" alt="Oynatıcı">
  <img src="docs/ekran/listeler.jpg" width="19%" alt="Listeler">
  <img src="docs/ekran/temizlik.jpg" width="19%" alt="Temizlik modu">
</p>

<sub>Ekran görüntülerindeki videolar Mixkit'in ücretsiz stok videoları.</sub>

## Neler var

- Videolar, fotoğraflar ya da ikisi birden tam ekran kaydırılır. Klasör klasör ya da ay ay gezebilirsin.
- Çift dokununca beğenirsin, kaç kere beğendiğin ve kaç kere izlediğin sayılır.
- Oynatıcı film makarası gibi: üstte kaçıncı videoda olduğun (0214 / 1284 gibi), altta çekim
  tarihi ve kaçıncı kez izlediğin yazar. İlerleme çubuğu parçalı bir şerit, sürükleyince önizleme
  karesi çıkar.
- Kenara basılı tutunca 2x hız, yatay tam ekran, kaldığın yerden devam, kare kare ilerleme, A-B tekrarı.
- Kısık videolarda ses %200'e kadar açılabiliyor. Ses dengeleme de var, bağıran videoyla fısıldayanı
  aynı seviyeye çekiyor.
- Temizlik: hiç izlemediğin ve çok yer kaplayan videolar önce gelir, sola kaydırıp işaretlersin, en
  sonda tek seferde silersin. Kopya videoları, 3 saniyeden kısa videoları, ekran görüntülerini,
  WhatsApp'tan gelenleri ve bulanık fotoğrafları ayrıca bulur. Silinenler 30 gün çöp kutusunda kalır.
- Silme modu: herhangi bir klasörde izlerken üç nokta menüsünden açılır, Temizlik'e gitmeden orada
  işaretleyip silersin.
- Kendi listelerini yaparsın (VLC'deki gibi): izlerken üç nokta menüsünden "Listeye ekle", listeler
  alttaki Listeler sekmesinde.
- Arama (dosya, klasör ya da yıl) ve sıralama: en yeni, en eski, en büyük, en uzun, en çok izlenen.
- Beğendiğin videolar temizlikte hiç önüne gelmez.
- Her ay en çok izlediklerinin özeti çıkar, istersen hikâye olarak paylaşırsın.
- Klasör gizleme (istersen PIN ya da parmak iziyle), kırpma, uyku zamanlayıcısı, küçük pencere.
- Telefonun açamadığı büyük videolar VLC ile oynatılır.
- İlk açılışta hareketleri anlatan kısa bir tanıtım çıkar.
- Türkçe ve İngilizce.

Veriler (beğeniler, izlenme sayıları) sadece telefonda ve seçtiğin bir klasörde tutulur. Uygulama
internete yalnızca yeni sürüm çıktı mı diye GitHub'a bakmak için bağlanıyor, bunu da Ayarlar'dan
kapatabilirsin.

## Hangi telefonda deneniyor

Her sürümü kendi telefonumda, vivo V50 Lite'ın 4G modelinde (V2441) deniyorum. Akıcılığı da
release build ile bu telefonda ölçüyorum. Orta seviye bir telefon: Snapdragon 685, 8 GB RAM, 6,77
inç 1080x2392 AMOLED ekran (120 Hz), 6500 mAh pil, Android 15 (Funtouch OS 15). Aynı ismin 5G
modeli farklı işlemcili, orada denemedim.

Bu telefonun donanımı H.264, HEVC ve VP9 videoları en fazla 1920x1088 çözünürlükte açabiliyor,
AV1 için donanım desteği yok. Kendi kamerası da en fazla 1080p 30 fps çekiyor. Bundan büyük
videolar (1440p, 4K, dikey 1440x1600 60 fps edit'ler) ve AV1 webm'ler otomatik olarak VLC'ye
geçiyor ve yine oynuyor. Sadece ilk açılışları biraz daha uzun sürüyor. Daha güçlü bir telefonda bu
videolar da doğrudan donanımla açılır.

## Sırada ne var

- iPhone sürümü istendi ama şimdilik yok. Apple'ın yıllık geliştirici ücreti var, kodun da büyük
  kısmı yeniden yazılmalı.

Bütün sürümlerde neyin değiştiği [CHANGELOG.md](CHANGELOG.md) dosyasında. Hata ya da fikir için
[Issues](../../issues) sayfasına yazabilirsin. Derlemek isteyenler için [GELISTIRME.md](GELISTIRME.md).

Kotlin, Jetpack Compose, Media3 ExoPlayer, libVLC ve Coil ile yazıldı. Geliştirirken
[Claude Code](https://claude.com/claude-code) kullanıyorum.
