# Oynatıcı · Makara görünümü (2.0 aşama 4)

Tarih: 2026-12-13 · Durum: Arda'nın onayını bekliyor · Görsel kaynak: Design tuvali "GaleriReels 2.0 Kimlik Taslakları" › **B3 · Tek kalp · otomatik AÇIK** ve **B3 · otomatik KAPALI** (aynı tuvalde A/B/C/B2 elenen seçenekler) · Üst tasarım: `2026-11-26-v2-makara-kimlik-design.md` aşama 4 · Token kaynağı: `DESIGN.md`

## Neden

- 2.0'ın amacı ilk bakışta "bu GaleriReels" dedirten kendine özgü bir kimlik. Ana ekran ve tanıtım Makara'ya geçti, **oynatıcı hâlâ Instagram'a benziyor**: hikâye halkalı yuvarlak avatar, "♫ Orijinal ses", kâğıt uçak paylaş, göz + sayı, kalp + sayı dizili sağ sütun.
- Sıra (Arda, 12-12): yeni oynatıcı → İngilizce ekran görüntüleri → Reddit. Reddit bu işi bekliyor.
- Arda (12-13): "önerini yapalım, bol commitli olsun, responsive tasarıma dikkat edelim".

## Hedefler

- Oynatıcı tuvaldeki B3'e benzer: üstte kare sayacı, sağda 4 kare düğme, altta tarih + "kaçıncı kez" satırı, ince parçalı kehribar şerit, en altta Sıradaki/Otomatik hapı.
- Bugünkü bütün özellikler yerini bulur; hiçbiri kaybolmaz (yer değiştirenler aşağıda).
- **Her ekran boyunda düzgün durur**: küçük ve büyük telefon, yatay tam ekran, bölünmüş ekran/küçük pencere, büyük yazı boyutu, çentik/kamera deliği, 3 tuşlu gezinme çubuğu.

## Hedef olmayanlar

- Oynatma motoru (`ReelsPlayback`, `VlcEngine`), hareketler (`ReelsGestures`), veri depoları değişmez. Bu bir **kabuk** değişikliğidir.
- Diyaloglar (bilgi, kırp, listeye ekle, PIN) yeniden çizilmez; zaten tema renklerinde.
- Ana ekrandaki Favoriler/Beğendiklerin kutuları birleştirilmez (ayrı karar, sonra konuşulacak).
- Yeni özellik eklenmez. Tek davranış farkı: kilit dikey ekranda da kullanılabilir (çizimde var).

## Kesinlikle olmaması gerekenler

- Instagram/TikTok'a benzeyen öğe: halka avatar, kâğıt uçak, göz/kalp + sayı dizili sütun, emoji (📷 ♫ 🔁 ☾).
- Herhangi bir boyutta düğmelerin üst üste binmesi, yazının kesilmesi, sistem çubuğunun ya da çentiğin altında kalması.
- Akıcılık kaybı: Arda'nın vivo V2441'inde release build ile ölçülen jank artmamalı. Bulanıklık/cam efekti yok; sararken birden çok kare çıkarılmaz.
- Bir özelliğin ulaşılamaz hale gelmesi (her eski düğme ya yerinde, ya ⋮ menüsünde, ya da hareketle).

## Yaklaşımlar

Sağ sütun için beş seçenek tuvalde yan yana çizildi:

| Seçenek | Sağ sütun | Neden seçilmedi / seçildi |
|---|---|---|
| A | Beğen, Favori, Hız, Kilit | Ses, tam ekran, paylaş menüye gömülüyordu |
| B | + Ses | Arda: "%200'ü kimse kullanmaz, paylaşı herkes kullanır". %200 zaten ses tuşuyla geliyor |
| C | Bugünkü 5 düğme + ⋮ | Kalabalık, Instagram sütunu |
| B2 | Beğen, Favori, Paylaş, Hız, Kilit | Arda: "beğen ve favori aynı şey gibi, alt alta garip" |
| **B3** ✓ | **Beğen (×3), Paylaş, Hız, Kilit** | Arda seçti. Tek kalp; favori ⋮'de ve tarih satırında işaret |

Otomatik geçiş için: (a) ⋮ menüsünde kalsın · (b) en alttaki "Sıradaki" satırı dokunulabilir hap olsun → **(b)**, Arda onayladı ("evet otomatik satırını B3'e ekle").

## Kararlaşanlar

### Ekran (dikey, normal boy)

```
 ‹    0214 / 1284         ⛶  ⋮
       KAMERA
                               ┌──┐
                               │♥ │  Beğen (beğenildiyse kehribar dolu)
                               └──┘  ×3
                               ┌──┐
                               │⇪ │  Paylaş
                               ├──┤
                               │1×│  Hız
                               ├──┤
                               │🔒│  Kilit
 24 Kasım 2026 · 18:33         └──┘
 ★ Favori · 12. kez izliyorsun
 Sessiz · Uyku 14 dk          (yalnız bir durum açıkken)
 02:14                    05:40
 ▮▮▮▮▮|▯▯▯▯▯▯▯
      ( Otomatik ↑ 0215 · 0:42 )
```

- **Üst çubuk:** geri · sayaç `0214 / 1284` (geçerli kare kehribar, Big Shoulders) + altında klasör adı BÜYÜK HARF · tam ekran · ⋮. Sayaç 4 haneli sıfır dolgulu; 10 000 ve üstünde doğal genişlik.
- **Sağ sütun (Arda seçti, B3):** Beğen, Paylaş, Hız, Kilit. 52 dp kare, köşe 18 dp, zemin perde (%55).
  - Beğen: bu açılışta beğenildiyse kehribar zemin + koyu dolu kalp, değilse krem çizgili kalp. Altında toplam beğeni `×3` (0 ise yok). Basılı tutunca bugünkü "beğeni geri al" menüsü. Zıplama animasyonu kalır.
  - Paylaş: kutudan çıkan ok simgesi (yeni `ic_share`); kâğıt uçak (`ic_send`) kalkar, Aylık özet'teki de değişir.
  - Hız: yazı `1×` / `1,5×`, 1× değilse kehribar. Dokununca bugünkü hız listesi.
  - Kilit: dokununca bugünkü kilit katmanı. Artık dikeyde de çalışır.
  - Silme modunda sütunun başına Sil düğmesi gelir (`Makara.Error`).
- **Alt bilgi:** 1. satır tarih + saat (Inter SemiBold 17). 2. satır: favoriyse küçük ★ "Favori ·", ardından "N. kez izliyorsun" (fotoğrafta "N. kez bakıyorsun"; ilk izlemede "İlk kez izliyorsun"). 3. satır yalnız bir durum açıkken: Sessiz / %200 / Uyku 14 dk (son dakikada saniyeli, kehribar) / A-B 0:10–0:40; küçük simge + metin, emoji yok. Fotoğrafta 2. satırın yanına boyut ve çözünürlük.
- **İlerleme:** üstte geçen/toplam süre, altında 12 parçalı 10 dp şerit (izlenen kehribar, kalan %28 krem) + 3 dp kehribar oynatma çizgisi. Dokunma alanı bugünkü gibi geniş.
- **Sararken (benim kararım):** şerit 10 → 24 dp büyür; üstünde **tek** önizleme karesi, film karesi çerçevesinde (kare zemini, 2 dp köşe) ve altında `02:14 / 05:40` Big Shoulders. DESIGN.md'deki "birden çok kareli film şeridi" yapılmaz: her kare ayrı çözülmek zorunda, vivo'da takılır. Bugünkü `SeekPreview` (yarım saniyelik adımlar) aynen kullanılır.
- **Sıradaki/Otomatik hapı (Arda onayladı):** en altta ortada, 30 dp hap, dokunma alanı 44 dp.
  - Kapalı (varsayılan): `Sıradaki ↑ 0215 · 0:42`, sönük kenar.
  - Açık: `Otomatik ↑ 0215 · 0:42`, kehribar kenar ve ok.
  - Dokununca `stats.autoAdvance` değişir, bilgi baloncuğu "Otomatik geçiş açık/kapalı".
  - Sıradaki fotoğrafsa süre yazılmaz. Son karedeyse ve silme modunda hap gizlenir.
- **⋮ menüsü** (sırası): Silme modu (kırmızı, varsa) · Favorilere ekle/çıkar (Android 11+) · Listeye ekle · Sırala › (bugünkü liste; silme modunda yok) · Beğeniyi geri al (beğeni varsa) · Sessize al / Sesi aç · %200 ses aç/kapat · Uyku zamanlayıcısı · Küçük pencerede oynat · A-B tekrarı · Kırp/sıkıştır · Kareyi kaydet · Bilgi. Video olmayan satırlar fotoğrafta yok (bugünkü gibi). Sığmadığı için sütundan düşen düğmeler (aşağıda) menünün başına eklenir.
  - Kalkan satırlar: Hız (sütunda), "Bitince: …" (hapta; Ayarlar'daki kalır).
- **Kalkanlar:** hikâye halkalı avatar ve `StoryRing`, "♫ Orijinal ses" satırı, göz + izlenme düğmesi (yerine 2. satır), sağ sütundaki ses düğmesi (ses tuşları + ⋮), sağ sütundaki ⋮ (üst çubuğa), üst çubuktaki sıralama düğmesi (⋮'ye).

### Responsive kurallar

Oynatıcı kabuğu ölçüsünü **pencereden** alır (`BoxWithConstraints`), `fullscreen` bayrağından değil. Böylece yatay tam ekran, bölünmüş ekran ve küçük pencere aynı kurallarla çözülür.

| Durum | Ölçüt (kabuğun yüksekliği) | Ne değişir |
|---|---|---|
| Normal | ≥ 560 dp | Yukarıdaki düzen: düğme 52 dp, aralık 14 dp, hap altta ortada |
| Sıkışık | 360–559 dp (yatay telefon, yarım ekran) | Düğme 44 dp, aralık 8 dp; hap alt bilginin 3. satırı olur (sola dayalı), şeridin altında yer kaplamaz; üst çubuk 48 dp |
| Çok sıkışık | < 360 dp | Sıkışık + beğeni sayısı ve 2.–3. bilgi satırı gizli; sütuna sığmayan düğmeler ⋮'ye |

- **Sütun sığdırma** (saf fonksiyon, testli): sıra Sil (silme modunda) → Beğen → Paylaş → Hız → Kilit. Üst çubuk ile ilerleme alanı arasındaki yüksekliğe sığmayan düğmeler sondan başlayarak düşer ve ⋮ menüsünün başına geçer. Beğen asla düşmez.
- **Genişlik:** alt bilgi en fazla 420 dp genişler (tablet/yatayda satır çok uzamasın); sütuna değmemesi için sağdan sütun genişliği + 12 dp boşluk. İlerleme şeridi tam genişlik, yatayda iki yanda 24 dp.
- **Sistem alanları:** kabuk `WindowInsets.safeDrawing` kullanır (durum çubuğu, gezinme çubuğu, çentik; yatayda çentik yan tarafta). Tam ekranda gizli çubuklar kaydırınca belirse de düğmeler altında kalmaz.
- **Yazı boyutu:** metinler sp, satırlar `maxLines = 1` + üç nokta; sabit yükseklikli kutuda metin yok (hap en az 30 dp, içerik büyürse büyür). Yazı boyutu 1,3'te hiçbir şey kesilmez.
- **Yatay tam ekran:** üst çubukta geri · sayaç · sade görünüm · tam ekrandan çık · ⋮ (Kilit sütunda olduğu için üst çubuktan kalkar). Kenar hareketleri (ses/parlaklık, iki parmak yakınlaştırma) aynen.
- **Fotoğraf:** sütunda Beğen, Paylaş, Kilit; ilerleme şeridi yok; hap fotoğrafta da var (otomatik geçiş fotoğrafı 5 sn gösterir).

### Renkler ve eski adlar

- Oynatıcı dosyaları (`ReelsChrome`, `ReelPage`, `ReelsScreen`, `ReelsIndicators`, `ReelsDeleteMode`) `Color.White`/eski adlar yerine `Makara.*` kullanır: beyaz → krem, karartmalar → perde rengi.
- `Colors.kt`'deki eski adlar (`LikeRed`, `InstaBlue`, `FavoriteYellow`, `CleanupGreen`, `DeleteRed`, `StoryRing`) bütün uygulamada `Makara.*` ile değiştirilir ve silinir (aşama 1'de "aşama 4'te kalkacak" diye bırakılmıştı).
- Aşama 1'den ertelenen: "beğenileri temizle" onayı kehribar değil `Makara.Error` (yıkıcı işlem).

### Akıcılık

- Kabuk ölçüleri kısıtlar değişince bir kez hesaplanır; sayaç yalnız sayfa değişince, ilerleme bugünkü gibi 100 ms'de bir okunur. Yeni animasyon yalnız sararken şeridin büyümesi (tek `animateDpAsState`).
- Ölçüm: release build, `gfxinfo` jank % ve 99. yüzdelik, aynı videolarda `main` ile karşılaştırma (aşama 1–2'deki gibi). Telefon verisi önce yedeklenir, sonra iki kopya da geri yüklenir; telefonun sesine dokunulmaz.

### Test

- Birim testleri (önce test): sayaç biçimi, sütun sığdırma, ölçü durumu (normal/sıkışık/çok sıkışık), hap metni, "N. kez" metni (TR + EN), yeni renk kontrastları (`ContrastTestUtil`).
- Görsel kontrol emülatörde (GR_API36): telefon boyu, küçük telefon (360×640 dp), tablet, yatay, bölünmüş ekran, yazı boyutu 1,3, 3 tuşlu gezinme. Ekran görüntüleri `docs/ekran`'a değil, iş günlüğüne.
- Telefonda (vivo): akıcılık ölçümü + Arda'nın el testi (kaydır, çift dokun, kenarlar, sarma, kilit dikey/yatay, hap, ⋮ menüsü, silme modu, PiP).

### Commit düzeni (Arda: "bol commitli")

Her adım derlenir ve testleri geçer, kendi commit'i olur. Kabaca: tasarım belgesi → DESIGN.md → yardımcı fonksiyonlar + testler → paylaş simgesi → üst çubuk → sağ sütun → alt bilgi → hap → ⋮ menüsü → ilerleme + sarma → responsive düzen → göstergelerin renkleri → eski renk adlarının silinmesi → kullanılmayan metin/simge temizliği. Dal: `ozellik/oynatici-makara`; bitince yerelde `main`'e birleştirilip push (PR yok).

## Yapımcıya kalanlar

Animasyon süreleri; hapın basma geri bildirimi; ⋮ menüsündeki simgeler; "N. kez" sayısının izlenme sayılmadan önce +1 gösterilmesi (sayı 1,5 sn sonra zıplamasın); İngilizce metinler; sıkışık durumda üst çubuğun tam ölçüleri; DESIGN.md'nin bu belgeye göre güncellenmesi (önce DESIGN.md, sonra kod).
