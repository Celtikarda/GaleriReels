# 2.4 · Kış sürümü: yıl özeti, anı bildirimi, kar, yeni göstergeler

Tarih: 2026-12-16 · Durum: Arda'nın onayını bekliyor · Görsel kaynak: Design tuvali "2026 Özetin" (https://claude.ai/artifact/UXGuwtCECxAK2p1kigKchW, 6 kart, Arda onayladı) · Bildirim sesi: `Desktop\a\GaleriReels-bildirim-sesleri\1-vurus.wav` (Arda seçti) · Token kaynağı: `DESIGN.md`

## Neden

- Arda'nın Claude aboneliği yakında bitiyor; bitmeden olabildiğince çok iş bitsin istiyor.
- Yıl sonu yaklaşıyor. Spotify Wrapped benzeri bir yıl özeti en çok şimdi işe yarar ve paylaşılırsa uygulamayı tanıtır (paylaşma kartında küçük "GaleriReels" yazısı ve repo adresi var).
- "Tarihte bugün" ana ekranda var ama kullanıcı uygulamayı açmazsa görmüyor. Arda bunun bildirim olarak gelmesini istiyor ("geçen seneden 3 videon var"), kendi sesimizle.
- Bazı parçalar eski duruyor: yatay tam ekrandaki "⏪ 10 sn ⏩" hapı, "2x İleri ⏩" rozeti, silme modundaki "✕" yazısı.
- Bazı yüksek çözünürlüklü videolar açılmadan önce 2-3 kez takılıyor.

## Hedefler

1. **Yıl özeti**: tuvaldeki 6 kart (Açılış, Aylar, En çok izlenen, Haftanın günleri, İzleyici tipi, Paylaş) hikâye gibi oynar. 20 Aralık – 15 Ocak arası Sen sekmesinde görünür.
2. **Anı bildirimi**: geçmiş yıllarda *tam bugün* çekilmiş video varsa saat 19:00 civarı tek bildirim, `1-vurus` sesiyle. 31 Aralık'ta aynı saatte "2026 özetin hazır".
3. **Ana ekranda kış**: Aralık ve Ocak'ta kar yağar, ekranın altında birikir, küçük bir kar küreme aracı geçip toplar. 31 Aralık – 1 Ocak'ta bir kez konfeti.
4. **Yeni göstergeler**: çift dokunma ileri/geri, 2× rozeti ve silme modu çıkışı Makara diliyle yeniden çizilir; emoji kalmaz.
5. **Büyük video takılması**: önce telefonda ölçülür, sebep bulunur, sonra düzeltilir.

## Hedef olmayanlar

- 2.5'e kalanlar: "Senin için" akışı, akış ayarları, WhatsApp bölümü, WhatsApp Durum paylaşımı.
- Play Store sürümü (güncelleme kontrolü olmayan ayrı derleme): ayrı iş, 2.4'ten sonra.
- Canlı hava durumu: konum ve internet gerekir, "veri toplamaz" sözünü bozar. Efekt sadece tarihe bakar.
- Başka kullanıcılarla karşılaştırma ("kullanıcıların %90'ından fazla"): uygulama veri toplamıyor, böyle bir sayı yok. Karşılaştırmalar sadece kişinin kendi geçmişiyle.
- Günün saatine bağlı izleyici tipi ("gece kuşu"): izleme saati kaydedilmiyor.
- Oynatıcı ekranında efekt: kar ve konfeti asla video oynarken çıkmaz.

## Kesinlikle olmaması gerekenler

- Gizli (kilitli) klasördeki bir videonun özette, paylaşma kartında ya da bildirimde görünmesi.
- Günde birden fazla bildirim; anı yokken boş bildirim; Arda'nın kapatabileceği bir ayarın olmaması.
- Ana ekranda kaydırırken akıcılığın düşmesi (vivo V2441, release build, gfxinfo ile ölçülür) ya da karın bir dokunuşu yutması.
- Paylaşma kartında kişisel video karesi (varsayılan olarak yok).
- Yapay zekâ kokan metinler. Kart yazıları tuvaldeki gibi kısa ve doğal kalır.

## Yaklaşımlar (nasıl yapılacağına dair seçimler)

Arda sonucu tarif etti, nasılını bana bıraktı. Aşağıdakiler benim seçimlerim:

| Konu | Seçenekler | Seçim ve neden |
|---|---|---|
| Bildirimin zamanlanması | (a) AlarmManager, 19:00–19:30 arası esnek pencere · (b) WorkManager günlük iş · (c) sadece uygulama açılınca | **(a)**. Yeni kütüphane gerekmiyor, saati WorkManager'dan daha tutarlı. Esnek pencere özel "tam saat" izni istemiyor. (c) bildirimin amacını bozuyor. |
| Kar çizimi | (a) Compose Canvas, kendi parçacık döngümüz · (b) Lottie animasyonu · (c) hazır video | **(a)**. Kar birikmesi ve aracın topladığı yer dinamik; hazır animasyon bunu yapamaz. Yeni kütüphane yok. |
| Paylaşma resmi | (a) ekrandaki kartı Compose'dan resme çevirmek · (b) aylık özetteki gibi android Canvas ile ayrıca çizmek | **(a)**. Paylaşılan resim ekrandakinin aynısı olur, tasarım iki kez yazılmaz. |
| Özetteki videonun oynaması | (a) ayrı, sessiz tek ExoPlayer · (b) Reels oynatıcısını paylaşmak | **(a)**. Reels'in motoruna dokunulmaz. ExoPlayer'ın açamadığı (VLC gereken) videoda küçük resim yavaşça yakınlaşır. |

## Kararlaşanlar

### 1. Yıl özeti

**Ne zaman görünür:** 20 Aralık – 15 Ocak. Ocak'ta önceki yılın özeti gösterilir. Sen sekmesinin en üstünde, "Bu ay" kutusunun üstünde amber bir "2026 ÖZETİN" kutusu çıkar. Yılda 10'dan az izleme varsa kutu çıkmaz.

**Kartlar** (tuvaldeki 2. tur hâliyle): her kart 5 sn sürer. Sağa dokunmak ileri, sola dokunmak geri götürür; basılı tutmak durdurur. Üstte 6 parçalı ilerleme çubuğu, geri tuşu ve ✕ özetten çıkarır.

| Kart | Gösterilen | Veri kaynağı |
|---|---|---|
| Açılış | toplam izleme, açılan yer (GB), "GaleriReels'i kurduğun günden bu yana" | `days` içinde o yılın günleri, `cleaned` |
| Aylar | izlenen ayların çubukları, en yüksek ay için "Ekim'e göre %71 daha fazla" gibi ilk ayla karşılaştırma | `days` aylara toplanır. 2'den az ay varsa kart atlanır |
| En çok izlenen | 1. video tam ekran, sessiz oynar; altta "48 KEZ" ve 2-5. videoların küçük resimleri. Küçük resme dokununca o video Reels'te açılır | o yılın günlük izlemeleri video bazında toplanır |
| Haftanın günleri | 7 yatay çubuk, en yüksek gün için "Cumartesi senin sinema günün" | `days` tarihinden haftanın günü |
| İzleyici tipi | tek ana tip + diğer tiplerden 2-3 çip | kurallar aşağıda |
| Paylaş | 9:16 amber afiş: 2 büyük sayı, 6 küçük sayı, tip, repo adresi. Düğmeler: Paylaş, Galeriye kaydet, Baştan izle | yukarıdakilerin hepsi |

**İzleyici tipi** (en yüksek puanlı tip seçilir, eşitlikte bu sırayla):
- *Tekrarcı*: izlenen videoların en az %40'ı 3 kez ya da daha fazla açılmış. Yazıdaki oran gerçek orandan yazılır.
- *Hafta sonu izleyicisi*: izlemelerin %40'ından fazlası Cumartesi ve Pazar günü (eşit dağılımda bu oran %29 olurdu).
- *Temizlikçi*: o yıl 1 GB'tan fazla yer açılmış.
- *Kâşif*: yukarıdakilerin hiçbiri tutmuyorsa. "Hep yeni bir şey açıyorsun" tonunda bir yazı.

**Sayım kuralları** (benim kararlarım): fotoğraf ve video izlemeleri birlikte sayılır, "BU YIL ÇEKTİM" sadece videoları sayar. Gizli klasörler ve silinmiş videolar hiçbir sayıda ve resimde yer almaz. "EN UZUN SERİ" o yıl içindeki en uzun aralıksız aktif gün sayısıdır.

**Paylaşma:** afiş PNG olarak çıkar. Paylaş düğmesi mevcut FileProvider ile paylaşır, "Galeriye kaydet" afişi `Pictures/GaleriReels` klasörüne yazar.

**Hesap ayrı dosyada:** `YearRecap.kt`, Android'e dokunmaz ve JVM testleriyle denenir (`YearRecapTest`). Arayüz `ui/YearRecapScreen.kt` dosyasında.

### 2. Bildirimler

- **Kanal:** "Anılar" bildirim kanalı, sesi `res/raw/memories.wav` (1-vurus). Android kanal sesini sonradan değiştirmeye izin vermiyor; ses artık seçildiği için sorun değil.
- **Zamanlama:** her gün 19:00–19:30 arasında esnek bir alarm. Alarm çalınca medya listesi arka planda okunur ve *tam bugün* çekilmiş, gizli klasörde olmayan videolar sayılır. ±3 günlük pencere ana ekranda kalır, bildirimde kullanılmaz. Hiç video yoksa bildirim gelmez.
- **Metin:** "Geçen yıl bugün · 3 video", "2 yıl önce bugün · 1 video". Birden çok yıl varsa: "Bugün 1 ve 3 yıl önce · 5 video". Bildirimde küçük resim yok; kilit ekranında video karesi görünmesin.
- **Dokununca:** uygulama açılır ve "Tarihte bugün" makarası Reels'te başlar.
- **31 Aralık:** aynı alarm o gün "2026 özetin hazır" bildirimini de atar, dokununca özet açılır. Aynı gün anı da varsa tek bildirimde birleşir: önce özet, altında anı satırı.
- **İzin (Android 13+):** ana ekranda ilk kez "Tarihte bugün" görününce üstünde küçük bir şerit çıkar: "Böyle günlerde haber verelim mi?" ve "Evet" / "Hayır" düğmeleri. "Evet" denince sistemin izin penceresi açılır. "Hayır" denirse şerit bir daha çıkmaz.
- **Ayarlar:** "Anı bildirimleri" anahtarı. Varsayılan değeri, izin verildiyse açık.
- **Yeniden kurma:** telefon yeniden başlayınca, saat ya da saat dilimi değişince ve her uygulama açılışında alarm yeniden kurulur. Bunun için `RECEIVE_BOOT_COMPLETED` izni eklenir.
- **vivo testi:** vivo arka plan uygulamalarını öldürebiliyor. Release build telefonda bir gece bırakılıp bildirimin geldiği doğrulanır. Gelmezse "pil kısıtlaması yok" ayarına yönlendiren bir satır eklemeyi ayrıca konuşuruz.

### 3. Ana ekranda kış

```
┌──────────────────────────┐
│ GALERIREELS        🔍 ⚙  │   ·  *    ·      kar taneleri ekranın önünde,
│   *      ·     *         │        ·   *     dokunuşları yutmaz
│ [Son izlenenler ...]     │
│      ·        *     ·    │
│ ▁▂▃▂▁▂▃▄▃▂▁   ▂▃▂▁▂▃▂▁▂  │ ← alt çubuğun hemen üstünde biriken kar
│ ═════[≡▣]►               │ ← küreme aracı soldan sağa geçer, önündeki karı toplar
│ [ Ana ][ Klasör ][ Sen ] │
└──────────────────────────┘
```

- **Ne zaman:** 1 Aralık – 31 Ocak, sadece ana ekran (Klasörler ve Sen sekmesinde yok, oynatıcıda asla yok).
- **Kar:** 30-40 tane, farklı boy ve hız, hafif yana salınım. Renk: krem, düşük opaklık. Taneler ekrana sabittir; içerik kayarken kar kaymaz.
- **Birikme:** yere düşen tane alt çubuğun hemen üstündeki kar yığınına eklenir. Yığın sütunlar hâlinde tutulur ve en fazla ~20 dp yükselir.
- **Küreme aracı:** yığın dolunca ya da en geç ~45 sn'de bir, küçük bir araç (amber gövde, krem bıçak, Makara çizgileriyle kendi çizimimiz) ~3 sn'de soldan sağa geçer. Önündeki kar bıçakta toplanır, arkası temiz kalır, sağ kenarda kar "puf" diye dağılır. Sonra yığın baştan birikir.
- **Konfeti:** 31 Aralık ve 1 Ocak'ta ana ekran o gün ilk açıldığında bir kez, ~2 sn, Makara renklerinde. O iki gün kar da yağmaya devam eder.
- **Durma:** uygulama arka plandayken, ana ekran görünmüyorken, pil tasarrufu açıkken ve sistem animasyonları kapalıyken çizim durur.
- **Ayar:** Ayarlar'da "Mevsim efektleri" anahtarı, varsayılanı açık.
- **Akıcılık:** tek Canvas, karede yeni nesne oluşturulmaz. Kabul ölçütü: vivo'da release build ile ana ekranda kaydırırken jank oranı efekt kapalıyken ölçülenden belirgin biçimde yüksek değil.
- **Hesap ayrı dosyada:** yığın ve araç mantığı `SnowPile` sınıfında, Android'den bağımsız ve test edilir.

### 4. Yeni göstergeler

- **Çift dokunma ileri/geri (yatay tam ekran):** emojili hap kalkar. Yerine dokunulan tarafta, kenardan yayılan yarım daire biçiminde koyu bir parlama (siyah, %25 opak) gelir. İçinde art arda yanıp sönen üç ok (amber'den kreme) ve altında Big Shoulders yazıyla saniye görünür. Art arda dokunuldukça saniye birikir ("10", "20", "30"), son dokunuştan ~600 ms sonra hepsi solar.
- **2× rozeti:** "2x İleri ⏩" yazısı yerine çizilmiş çift ok ikonu ve Big Shoulders "2×" içeren bir hap. Metinlerden emoji kalkar (`ff_badge`, `rew_badge`, TR ve EN).
- **Silme modu çıkışı:** "✕" yazı karakteri yerine `ic_close` vektör ikonu, 44 dp dokunma alanı.
- **Başarım emojileri** (🗺️ ❤️ ⭐ ve diğerleri): Arda'nın kararına bağlı (açık sorulara bakın).

### 5. Büyük video takılması

Neyin değişeceği ölçmeden belli değil. Plan şu:

1. Arda takılan 2-3 videoyu söyler (klasör, yaklaşık tarih ya da adı).
2. vivo'da release build açılır. `GaleriAcilis` logları ve ExoPlayer olayları kaydedilir. Ölçülenler: hangi motorun seçildiği, ExoPlayer'dan VLC'ye geçiş olup olmadığı, ilk karenin kaç ms'de geldiği.
3. Koddan çıkan şüpheler (hepsi doğrulanacak, varsayılmayacak):
   - `DecoderCheck` kararları sadece bellekte tutuluyor. Uygulama her açıldığında aynı video önce ExoPlayer ile denenip takılıyor ve sonra VLC'ye geçiyor olabilir.
   - Takılma tespiti (`onDroppedVideoFrames`) sadece yazılım çözücüde çalışıyor. Donanım çözücü 4K/60'ta zorlanırsa hiç VLC'ye geçilmiyor olabilir.
   - Dosya başlığını okuma (`probe`) büyük dosyada geç kalıyor olabilir.
4. Düzeltme kanıta göre seçilir. Kabul ölçütü: aynı videolar vivo'da gözle görülür takılma olmadan açılır ve ilk kare süresi önceki ölçüme göre düşer.

### 6. Diğer

- "Şununla aç" (a9909a7) telefonda denenir: Dosyalar ve WhatsApp'tan video açma.
- Bütün yeni metinler Türkçe ve İngilizce eklenir (`values`, `values-tr`).
- Sürüm 2.4 (versionCode 36). Yayın adımları `GELISTIRME.md`'de olduğu gibi. Push ve yayın Arda'nın onayıyla.

## Sıra ve takvim

Özet 20 Aralık'ta görünmeye başladığı için ilk o biter:

1. Yıl özeti (hesap + testler, sonra kartlar)
2. Bildirimler ve izin şeridi
3. Kar, küreme aracı, konfeti
4. Yeni göstergeler
5. Takılma: Arda videoları söyleyince ölçüm ve düzeltme. Yetişmezse 2.4.1'e kalır.
6. vivo'da tam deneme (bildirim için bir gece), yayın ~20 Aralık

## Kurucuya kalanlar

- Kart geçiş animasyonları, konfeti fiziği, kar tanesi sayısı ve hızları: tuvaldeki görünüme ve vivo ölçümüne göre ayarlanır.
- Yıl özetinde sayı biçimi (1.284, 12,4 GB) mevcut `formatCount` / `formatSize` ile.
- Kart yazılarının tam metni tuvaldeki örneklerin tonunda. Sayıya göre değişen cümleler (ör. "neredeyse haftada bir") basit eşiklerle seçilir.

## Açık sorular (Arda)

1. Hangi videolar takılıyor? 2-3 örnek yeter: klasörü ya da yaklaşık tarihi.
2. Başarım ekranındaki emojiler kalsın mı, yoksa Makara tarzı çizilmiş ikonlar mı olsun?
