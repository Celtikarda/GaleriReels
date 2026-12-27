# GaleriReels

<details>
<summary><b>🇹🇷 Türkçe</b> (açmak için tıkla)</summary>

Telefonumda yüzlerce video birikmişti ve çoğuna bir daha hiç bakmıyordum. GaleriReels galerideki
videoları Reels gibi alt alta kaydırarak izletiyor. Bu sırada istemediklerini silmek de kolaylaşıyor.

Android 8.0 ve üstünde çalışır. Temizlik, silme modu ve çöp kutusu Android 11 ve üstünde var, çünkü
Android çöp kutusunu 11. sürümde getirdi. APK'yı [Releases](../../releases) sayfasından indirebilirsin.
Önceki sürümün üstüne kurulur, veriler silinmez. 2.4'ten itibaren iki APK var: çoğu telefon için
`arm64-v8a`, eski ya da 32-bit telefonlar için `armeabi-v7a`. Emin değilsen önce `arm64-v8a`'yı dene,
kurulmazsa diğerini indir.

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
- Her gün yeni bir makara: 10 kısa kare, geçmiş yıllarda bugün çektiklerin başta.
- İlk açılışta doğrudan ilk video oynar, hareketler ilk üç videoda birer ipucuyla anlatılır.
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

</details>

I had hundreds of videos piling up on my phone and never looked at most of them again. GaleriReels
lets you scroll through your gallery videos one after another, like Reels. It also makes it easy to
delete the ones you don't want along the way.

It runs on Android 8.0 or newer. Cleanup, delete mode and the trash need Android 11 or newer,
because Android added the trash in version 11. You can download the APK from the
[Releases](../../releases) page. It installs over the previous version and keeps your data. Since
2.4 there are two APKs: `arm64-v8a` for most phones and `armeabi-v7a` for older or 32-bit phones.
If you're not sure, try `arm64-v8a` first and get the other one if it doesn't install.

<p>
  <img src="docs/ekran/en/home.jpg" width="19%" alt="Home screen">
  <img src="docs/ekran/en/most-replayed.jpg" width="19%" alt="Most replayed">
  <img src="docs/ekran/en/player.jpg" width="19%" alt="Player">
  <img src="docs/ekran/en/lists.jpg" width="19%" alt="Lists">
  <img src="docs/ekran/en/cleanup.jpg" width="19%" alt="Cleanup mode">
</p>

<sub>The videos in the screenshots are free stock clips from Mixkit.</sub>

## What it does

- Scroll through videos, photos or both in full screen. You can browse folder by folder or month by
  month.
- Double tap to like. The app counts how many times you liked and watched each video.
- The player looks like a film reel: the top shows where you are (like 0214 / 1284), the bottom
  shows the date it was shot and how many times you've watched it. The progress bar is a segmented
  strip that shows a preview frame while you drag.
- Hold the edge for 2x speed, landscape full screen, resume where you left off, frame-by-frame
  stepping, A-B repeat.
- Quiet videos can go up to 200% volume. There is also volume leveling, so a loud video and a
  whispering one end up at the same level.
- Cleanup: videos you never watched and that take up a lot of space come first. Swipe left to mark
  them and delete everything at once at the end. It also finds duplicates, videos shorter than 3
  seconds, screenshots, files from WhatsApp and blurry photos. Deleted files stay in the trash for 30
  days.
- Delete mode: open it from the three-dot menu while watching any folder, and mark and delete right
  there without going to Cleanup.
- Your own lists (like in VLC): "Add to list" from the three-dot menu while watching, the lists are in
  the Lists tab at the bottom.
- Search (file, folder or year) and sorting: newest, oldest, largest, longest, most watched.
- Videos you liked never show up in Cleanup.
- Every month you get a recap of what you watched most, and you can share it as a story.
- Hidden folders (optionally behind a PIN or fingerprint), trimming, sleep timer, picture-in-picture.
- Large videos the phone can't decode are played with VLC.
- A new reel every day: 10 short clips, starting with what you shot around this day in past years.
- The first launch goes straight to your first video. The gestures are explained with one hint each on the
  first three videos.
- English and Turkish.

Your data (likes, view counts) stays on the phone and in a folder you choose. The app only goes
online to ask GitHub whether there is a new version, and you can turn that off in Settings.

## Which phone it's tested on

I test every version on my own phone, the 4G model of the vivo V50 Lite (V2441), and measure
smoothness there with a release build. It's a mid-range phone: Snapdragon 685, 8 GB RAM, 6.77 inch
1080x2392 AMOLED screen (120 Hz), 6500 mAh battery, Android 15 (Funtouch OS 15). The 5G model with
the same name has a different chip and I haven't tried it.

This phone's hardware decodes H.264, HEVC and VP9 up to 1920x1088 and has no AV1 support. Its own
camera records at most 1080p 30 fps. Anything bigger (1440p, 4K, vertical 1440x1600 60 fps edits)
and AV1 webm files switch to VLC automatically and still play. They just take a bit longer to open
the first time. On a stronger phone these videos open directly with the hardware decoder.

## What's next

- People asked for an iPhone version, but there isn't one for now. Apple charges a yearly developer
  fee, and most of the code would have to be rewritten.

Changes in every version are in [CHANGELOG.md](CHANGELOG.md) (Turkish). For bugs or ideas, use the
[Issues](../../issues) page. Build instructions are in [GELISTIRME.md](GELISTIRME.md) (Turkish).

Written with Kotlin, Jetpack Compose, Media3 ExoPlayer, libVLC and Coil. I use
[Claude Code](https://claude.com/claude-code) while developing it. Licensed under GPL-3.0.
