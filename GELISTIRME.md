# Geliştirici rehberi

Bu dosya projeye sonradan bakacak kişi (ya da yapay zekâ) için: nasıl derlenir, nasıl imzalanır,
nasıl yayınlanır, kod nerede ne yapar ve nelere dikkat edilmeli. Kullanıcıya yönelik tanıtım ve
yol haritası [README](README.md)'de.

## Derleme

- Android Studio'nun içindeki JDK ile: `JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew assembleDebug`
- İki dağıtım (flavor) var: `github` (güncelleme bildirimi açık, INTERNET izni var) ve `play`
  (güncelleme bildirimi ve Ayarlar'daki kartı yok, INTERNET izni kaldırılmış; Play, uygulamanın
  kendini Play dışından güncellemesine izin vermez).
- GitHub için imzalı APK'lar: `./gradlew assembleGithubRelease` → mimari başına bir APK,
  `app/build/outputs/apk/github/release/app-github-arm64-v8a-release.apk` ve `…-armeabi-v7a-release.apk`
- Play Store için AAB: `./gradlew bundlePlayRelease` → `app/build/outputs/bundle/playRelease/app-play-release.aab`
- Telefona debug kurmak: `./gradlew installGithubDebug`
- Mimariler (libVLC her biri için ~25 MB): GitHub'da `arm64-v8a` ve `armeabi-v7a` ayrı APK
  (`splits.abi`, sadece `assembleGithub…` görevlerinde açılır). Play AAB'si `arm64-v8a`,
  `armeabi-v7a`, `x86_64` (Chromebook) içerir; Play her cihaza yalnız kendi parçasını gönderir.
  `assembleGithubDebug` / `installGithubDebug` bölünmez, dört mimari de içinde (emülatöre de kurulur).
- 32-bit'i 64-bit telefonda denemek: `adb install --abi armeabi-v7a <apk>`
- `jniLibs.useLegacyPackaging = true`: VLC kütüphanesi APK içinde sıkıştırılır, APK ~28 MB.

## İmza (önemli)

- Debug ve release APK'lar **aynı anahtarla** imzalanır; böylece biri diğerinin üstüne kurulur
  ve telefondaki veriler (beğeni, izlenme) silinmez.
- Anahtar ve şifresi **repoda değildir**: proje kökündeki `keystore.properties` dosyasından okunur
  (`.gitignore`'da). Biçimi:

  ```properties
  storeFile=C:/…/galerireels.jks
  storePassword=…
  keyAlias=galerireels
  keyPassword=…
  ```

- Anahtar dosyası proje sahibinin bilgisayarında ve telefonunda `Documents/GaleriReels İmza`
  klasöründedir. **Kaybolursa** yeni sürümler eskisinin üstüne kurulamaz; kullanıcı uygulamayı
  silip yeniden kurmak zorunda kalır (veriler seçtiği klasörden geri gelir, bkz. Veriler).
- `keystore.properties` yoksa release APK imzasız çıkar (GitHub'dan indirip derleyen için).

## Sürüm çıkarma

1. `app/build.gradle.kts`: `versionCode` +1, `versionName` (yeni özellik → 0.x, düzeltme → 0.x.y)
2. README'deki yol haritasını güncelle
3. Commit, `git tag -a v0.x -m "v0.x"`, `git push origin main v0.x`
4. `./gradlew assembleGithubRelease`, iki APK'yı `GaleriReels-v0.x-arm64-v8a.apk` ve
   `GaleriReels-v0.x-armeabi-v7a.apk` adıyla kopyala
5. `gh release create v0.x GaleriReels-v0.x-arm64-v8a.apk GaleriReels-v0.x-armeabi-v7a.apk --title "…" --notes-file notlar.md --latest`
   (arm64 önce: 2.3 ve öncesinin güncelleme bildirimi listedeki ilk APK'yı indirir; 2.4'ten
   itibaren uygulama telefonun mimarisine göre seçer, `UpdateChecker.pickApk`)

Commit e-postası: hesap e-postayı gizli tutuyor, repoda `user.email` GitHub'ın
`…@users.noreply.github.com` adresine ayarlı (gmail'li commit'i GitHub reddediyor).

## Kod haritası (`app/src/main/java/com/celtikarda/galerireels/`)

| Dosya | Ne yapar |
|---|---|
| `MediaRepository` | Galeriden (MediaStore) video ve fotoğrafları okur: boyut, dönüklük, favori, klasör |
| `VideoItem` | Bir video veya fotoğraf (`isPhoto`), `MediaMode` ve `ThemeMode`; `key` = dosya adı + boyut |
| `GalleryViewModel` | Klasörler, açık liste, beğeni/favori/temizlik/aylık özet işlemleri |
| `StatsStore` | Beğeni, izlenme, günlük geçmiş, temizlik kaydı; JSON olarak iki yere yazar |
| `MonthlyRecap` | Aylık özet verisi ve 1080×1920 paylaşılabilir özet kartı (`RecapCardShare`) |
| `ForYou` | "Senin için" sırası: sevilen, hiç izlenmeyen ve unutulanlar dönüşümlü, yeni izlenenler sonda (varsayılan sıra) |
| `DailyReel` | BUGÜN makarasının günlük seçimi; ayarlarda içerik türüne göre saklanır (`daily_VIDEOS` …), gün boyu değişmez |
| `FirstRun` | İlk açılışın kararları: başlangıç türü, hareket ipuçları (`ui/PlayerHints`), klasör sorusunun zamanı |
| `MemoryAlarm`, `MemoryNotify` | Akşam bildirimi ve hangisinin atılacağı (`eveningNotice`: özet, anı, günün makarası) |
| `AudioFocus` | VLC'nin ses önceliği: müzik susar, başka uygulama çalınca ya da kulaklık çıkınca video durur (ExoPlayer kendisi yapar) |
| `Memories` | Geçmiş yıllarda bugünlerde (±3 gün) çekilen videoları bulur ("Tarihte bugün") |
| `DuplicateFinder` | 64-bit algısal görüntü özeti (dHash) ve Hamming mesafesiyle benzer/kopya video tespiti |
| `BackgroundPlayService` | Arka planda oynatma ön plan servisi ve bildirim çubuğu kontrolleri (oynat/durdur/sonraki) |
| `Achievements` | 8 başarım rozeti ve açılma koşulları |
| `ResumeStore` | Uzun videolarda kaldığın yer (SharedPreferences, en fazla 300 video) |
| `VideoFrames` | Sarma önizlemesindeki kareler (`SeekPreview`) ve kareyi fotoğraf olarak kaydetme |
| `DataFolder` | Kullanıcının seçtiği klasör (SAF): `Documents/GaleriReels` |
| `ReelsPlayback` | Oynatma: 3 ExoPlayer (önceki/ekrandaki/sonraki hazır bekler) + 1 VLC; %200 ses yükseltme; izlenme sayımı |
| `DecoderCheck` | Video ExoPlayer ile mi VLC ile mi oynatılacak (dosya başlığı + telefonun çözücü sınırları) |
| `VlcEngine` | libVLC sarmalayıcı; bütün başlat/durdur çağrıları ayrı iş parçacığında |
| `MediaActions` | Favori / çöp kutusu / kalıcı silme istekleri (Android 11+, onay penceresi) |
| `VideoThumb` | Küçük resim; sistemin resmi simsiyahsa videonun içinden kare alır |
| `ui/ReelsScreen` | Reels ekranı (temizlik modu da burada: `Album.CLEANUP`) |
| `ui/RecapScreen`, `ui/AchievementsScreen` | Aylık özet ve başarımlar ekranları |
| `ui/AlbumsScreen`, `ui/SettingsScreen`, `ui/GaleriReelsApp` | Ana ekran, ayarlar, ekran akışı |
| `HomeData` | Ana ekranda görünen her şeyin hesaplanmış hâli; arka planda hesaplanır, ekran hazır paketi gösterir |
| `ui/HomeMotion` | Ana ekranın hareketleri: videonun karesinden açılıp karesine dönmesi, mozaikte sıra değişimi; oynatıcı açıkken ana ekranın beklediği `Backstage` |
| `ui/Motion` | Ortak hareket eğrisi ve hafif mod (`rememberLightMotion`: az bellek, pil tasarrufu, animasyon kapalı) |
| `ui/BottomSheet`, `ui/ReelsMenu` | Alttan gelen kart ve oynatıcının ⋮ menüsü |
| `ui/SettingsParts` | Ayarların parçaları: anahtarlı satır, altı çizgili seçim, kenar seçici |
| `ui/FitWords` | Dar kutuda büyük yazıyı en uzun kelime sığacak kadar küçültür |
| `AppLanguage` | Uygulama dili (telefonun dili / Türkçe / English) ve `str()` / `plural()` metin yardımcıları |

## Diller

- Kodda ekranda görünen metin **yazılmaz**: `str(R.string.x)`, sayılı metinler `plural(R.plurals.x, n, …)`.
  Yeni metin eklerken iki dosyaya birden ekle: `res/values/strings.xml` (İngilizce, varsayılan) ve
  `res/values-tr/strings.xml` (Türkçe). Türkçe telefonlar Türkçe, diğer bütün diller İngilizce görür.
- Dil Ayarlar › Dil'den seçilir. Android 13+ bunu sistemin uygulama dili ayarına yazar (`LocaleManager`,
  `xml/locales_config`); 12 ve öncesinde SharedPreferences + `attachBaseContext` (`AppLanguage.wrap`).
- Tarih, sayı ve boyut biçimleri seçili dile göre (`ui/Format.kt`): "9 Kasım 2026" / "November 9, 2026",
  "1.234" / "1,234".
- Birim testleri `TestStrings.use("tr" | "en")` ile metinleri doğrudan strings.xml'den okur.

## Veriler

- Beğeni, izlenme, günlük izleme geçmişi, temizlenen bayt ve çöp kutusu listesi tek bir JSON'da
  (`galerireels-veri.json`, `format: 2`). İki kopya: uygulamanın içinde (hızlı açılış) ve
  kullanıcının seçtiği klasörde (uygulama silinse de kalsın diye). Uygulama yeniden kurulup aynı
  klasör seçilince veriler birleştirilerek geri gelir.
- Klasör seçme penceresi doğrudan `Documents/GaleriReels`'te açılır (önceden MediaStore ile
  oluşturulur), izin **sadece o klasöre** alınır. Bütün `Documents`'a izin alınmamalı: orada
  imza anahtarı da duruyor.
- Favoriler telefonun galerisiyle ortak (MediaStore `IS_FAVORITE`); uygulamada ayrı tutulmaz.
- Temizlikte silinenler Android çöp kutusuna gider (`createTrashRequest`), 30 gün sonra Android siler.

## Telefonda test

- Debug sürümde test kapıları:
  - `adb shell am start -S -n com.celtikarda.galerireels/.MainActivity --el open_video_id <id>`
  - `… --ela open_cleanup_ids <id>,<id>` (temizliği bu videolarla başlatır)
- Açılış süreleri logcat'te `GaleriAcilis` etiketiyle. vivo `logcat -d`'de satır yutuyor;
  logcat'i arkada akıtıp dosyaya yazın.
- **Silme ve favori testlerini asla kullanıcının gerçek videolarıyla yapmayın.** Küçük bir videoyu
  `/sdcard/Movies/GRTest/` içine kopyalayıp `MEDIA_SCANNER_SCAN_FILE` yayınıyla galeriye ekleyin,
  testten sonra silin. Her dokunmadan önce ekran görüntüsüne bakın; bir keresinde körlemesine
  yapılan kaydırma kullanıcının 2,4 GB'lık videosunu işaretledi (onay penceresinde reddedildi).
- Test sırasında açık kalan videolar izlenme olarak sayılır; testten sonra kayıttan çıkarın.

## Bilinen tuzaklar

- **Ana ekran oynatıcının arkasında kurulu kalır (`Backstage`).** Bellekten çıkarılırsa video kapanınca
  tek karede baştan kurulur, vivo'da dönüş hareketi 118-174 ms donuyordu. `AlbumsScreen`'e yeni veri
  eklerken `vm`'den doğrudan okuma: `HomeData`'ya koy, yoksa video izlenirken ana ekran arkada yeniden
  çizilir. Ekran artık sıfırdan kurulmadığı için sırası değişen yatay şeritler `rememberStripState`
  kullanır; yoksa başa geçen kare solda, ekran dışında kalır.
- **ExoPlayer dururken de ses önceliğini bırakmaz.** Uygulama arkadayken açılan müzik `AUDIO_FOCUS_LOSS`
  gönderir; bu "kullanıcı durdurdu" sayılırsa dönünce video oynamaz (`ReelsPlayback.onPlayWhenReadyChanged`).
- **Emülatörde `input swipe`:** hareket ekranın yarısından kısaysa sayfa geri döner (yavaş emülatörde hız
  ölçülemiyor). Sonraki videoya geçmek için en az 1600 piksel kaydırın.
- **VLC açılırken gelen `pause()` yok sayılır.** Yüzey beklenirken ya da "Opening" durumunda duraklatılan
  video sonradan kendiliğinden oynar; bu yüzden istenen durum `VlcEngine.wanted` içinde tutulur.
- **VLC yazı tipi taraması:** VLC altyazı için telefondaki bütün yazı tiplerini tarıyor (vivo'da
  342 dosya); önbellek yokken yarım dakika sürüyor ve video açılmıyordu. `--no-spu
  --text-renderer=none` ile kapalı; açmayın.
- **VLC ana iş parçacığında durdurulmamalı:** `MediaPlayer.stop()` VLC'nin iş parçacığını bekliyor,
  ana iş parçacığında uygulamayı donduruyordu (ANR). `VlcEngine` hepsini `vlc-control`'da yapıyor.
- **VLC ses çevirici (soxr):** VLC sesi Android'e 48000 Hz verir, 44100 Hz videoları kendisi
  çevirir. Varsayılan çevirici sesi cızırtılı/"elektronik" yapıyordu; `--audio-resampler=soxr`
  ile düzeldi, kaldırmayın. Ses bozuksa önce şunları eleyin (vivo'da hepsi temiz çıktı): işlemci
  yükü, `underrun` sayısı (`dumpsys media.audio_flinger`), ses dengeleme, hız değiştirme.
- **Ses dengeleme ayarları:** Sert sıkıştırma (5 ms atak, 6:1) sesi bozuyordu; şimdiki eğri
  30/500 ms, 3:1, +12 dB. `VARIANT_FAVOR_TIME_RESOLUTION` vivo'da sesi tamamen kesiyor; açmayın.
  VLC'nin kendi `audio-filter`/`normvol` süzgeçleri libVLC'de çalışmıyor; dengeleyici VLC'nin ses
  oturumuna (`--audiotrack-session-id`) takılıyor.
- **Donanım çözücü sınırı:** Bu telefonda (Snapdragon 685) H.264/HEVC/VP9 en fazla 1920x1088;
  AV1 donanımı yok. 1440x1600@60 ve bazı AV1 webm'ler VLC'ye gider.
- **Kaydırıcı (Pager) ekrandaki videoyu anahtarıyla yerinde tutar:** listeye eleman ekleyince
  ekrandaki bir sonraki sayfaya kayar; bir kare bekleyip `scrollToPage` gerekir (Geri al'da var).
- ANR raporları: `adb shell dumpsys dropbox --print data_app_anr` (bütün iş parçacıklarının
  yığını içinde). Root olmadığı için `debuggerd` çalışmaz.
