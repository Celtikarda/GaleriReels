---
version: alpha
name: GaleriReels — Makara
description: GaleriReels 2.0 görsel kimliği. Galeri bir film makarasıdır; videolar karedir, klasörler kutudur.
colors:
  primary: "#FFB547"
  on-primary: "#120F0D"
  background: "#120F0D"
  on-background: "#F5EDE3"
  surface: "#1E1915"
  on-surface: "#F5EDE3"
  surface-high: "#2B241F"
  outline: "#3A302A"
  on-surface-soft: "#D8CCBE"
  on-surface-muted: "#A89B8C"
  scrim: "#120F0D"
  error: "#B3261E"
  on-error: "#FFFFFF"
typography:
  display:
    fontFamily: Big Shoulders Display
    fontSize: 30px
    fontWeight: "800"
    lineHeight: 32px
    letterSpacing: 0.01em
  display-lg:
    fontFamily: Big Shoulders Display
    fontSize: 40px
    fontWeight: "800"
    lineHeight: 41px
    letterSpacing: 0.01em
  counter:
    fontFamily: Big Shoulders Display
    fontSize: 20px
    fontWeight: "800"
    lineHeight: 20px
  counter-sm:
    fontFamily: Big Shoulders Display
    fontSize: 13px
    fontWeight: "600"
    lineHeight: 14px
  title:
    fontFamily: Inter
    fontSize: 15px
    fontWeight: "600"
    lineHeight: 20px
  body:
    fontFamily: Inter
    fontSize: 15px
    fontWeight: "400"
    lineHeight: 22px
  body-sm:
    fontFamily: Inter
    fontSize: 13px
    fontWeight: "400"
    lineHeight: 18px
  label:
    fontFamily: Inter
    fontSize: 14px
    fontWeight: "600"
    lineHeight: 18px
  overline:
    fontFamily: Inter
    fontSize: 12px
    fontWeight: "600"
    lineHeight: 16px
    letterSpacing: 0.16em
rounded:
  frame: 2px
  sm: 4px
  DEFAULT: 6px
  tile: 8px
  control: 18px
  bar: 24px
  full: 9999px
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 20px
  xl: 28px
  margin: 20px
  touch: 44px
components:
  button-primary:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    height: 44px
    padding: 16px
  button-danger:
    backgroundColor: "{colors.error}"
    textColor: "{colors.on-error}"
    typography: "{typography.label}"
    rounded: "{rounded.full}"
    height: 44px
    padding: 16px
  screen:
    backgroundColor: "{colors.background}"
    textColor: "{colors.on-background}"
    typography: "{typography.body}"
  card-resume:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.DEFAULT}"
    padding: 10px
  film-strip:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.primary}"
    typography: "{typography.counter-sm}"
    rounded: "{rounded.DEFAULT}"
  perforation:
    backgroundColor: "{colors.background}"
    rounded: "{rounded.frame}"
    width: 12px
    height: 8px
  section-title:
    textColor: "{colors.on-background}"
    typography: "{typography.display}"
  overline:
    textColor: "{colors.on-surface-muted}"
    typography: "{typography.overline}"
  chip-month:
    backgroundColor: "{colors.background}"
    textColor: "{colors.on-background}"
    typography: "{typography.counter}"
    rounded: "{rounded.DEFAULT}"
    height: 56px
  chip-month-active:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.counter}"
    rounded: "{rounded.DEFAULT}"
    height: 56px
  chip-month-outline:
    backgroundColor: "{colors.outline}"
  tile-mosaic:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.primary}"
    typography: "{typography.counter}"
    rounded: "{rounded.tile}"
  canister:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.title}"
    rounded: "{rounded.DEFAULT}"
    padding: 10px
  canister-rim:
    backgroundColor: "{colors.surface-high}"
  nav-bar:
    backgroundColor: "{colors.surface-high}"
    textColor: "{colors.on-surface-muted}"
    rounded: "{rounded.full}"
    width: 320px
    height: 64px
  nav-item-active:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    typography: "{typography.title}"
    rounded: "{rounded.full}"
    width: 130px
    height: 48px
  bottom-sheet:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface}"
    typography: "{typography.body}"
    rounded: "{rounded.bar}"
  sheet-tile:
    backgroundColor: "{colors.surface-high}"
    textColor: "{colors.on-surface}"
    rounded: 12px
    height: 66px
  sheet-tile-active:
    backgroundColor: "{colors.primary}"
    textColor: "{colors.on-primary}"
    rounded: 12px
    height: 66px
  setting-row:
    backgroundColor: "{colors.background}"
    textColor: "{colors.on-background}"
    typography: "{typography.title}"
    height: 64px
  year-rail:
    backgroundColor: "{colors.surface}"
    textColor: "{colors.on-surface-muted}"
    typography: "{typography.counter-sm}"
    rounded: "{rounded.full}"
    width: 38px
  player-action:
    backgroundColor: "{colors.scrim}"
    textColor: "{colors.on-surface}"
    rounded: "{rounded.control}"
    size: 46px
  player-meta:
    textColor: "{colors.on-surface-soft}"
    typography: "{typography.body-sm}"
  seek-bar:
    backgroundColor: "{colors.primary}"
    rounded: "{rounded.frame}"
    height: 10px
  tutorial-card:
    backgroundColor: "{colors.background}"
    textColor: "{colors.on-background}"
    typography: "{typography.display-lg}"
---

## Overview

GaleriReels'in kimliği **Makara**: uygulamanın adındaki "reel" kelimesinden doğar. Galeri bir film makarasıdır — videolar **kare**, klasörler film **kutusu**, kullanıcının izleme alışkanlığı makaranın şeklini belirler ("çok izlediğin büyür"). Hedef duygu: sıcak, sinemaya özgü, sakin ama canlı; insan aşağı kaydırdıkça bir sonraki makarayı görmek istesin.

Bu bir başka uygulamanın kopyası değildir: Instagram gradyanı, iOS grileri ve "InstaBlue" tamamen kalkar. Tek, koyu tema vardır (açık tema 2.0'da yok). Kaynak taslak: Design tuvalindeki "D · Makara + Mozaik", "D · Oynatıcı", "D · Tanıtım".

## Colors

- **Makara siyahı** (`background` #120F0D): her ekranın zemini. Saf siyah değil, sıcak; videoyu öne çıkarır, gece gözü yormaz.
- **Kehribar** (`primary` #FFB547): imza renk. Yalnızca *şu an* ve *eylem* için: seçili sekme, seçili ay, oynat/devam düğmesi, ilerleme, kare numaraları, çok izlenen sayacı. Bir ekranda en fazla 3–4 kehribar öğe olsun; her şey kehribar olursa hiçbir şey öne çıkmaz.
- **Kare zemini** (`surface` #1E1915): kartlar, film şeridi gövdesi, alt menü, yıl şeridi.
- **Kutu kenarı** (`surface-high` #2B241F) ve **çizgi** (`outline` #3A302A): ayırıcılar, seçili olmayan ay çerçevesi, film kutusu kenarı.
- **Metin** (`on-background` #F5EDE3 krem beyaz), **yumuşak metin** (`on-surface-soft` #D8CCBE, video üstü bilgi), **sönük metin** (`on-surface-muted` #A89B8C, tarih, sayı, üst etiket).
- **Perde** (`scrim` #120F0D): video üstündeki düğmelerin arkası; %55 opaklıkla kullanılır, üst ve alt kenar karartması da bu renkten saydama geçer.
- **Sil** (`error` #B3261E): yalnızca silme onayı ve silme modu.

## Typography

- **Big Shoulders Display** (dar, uzun, afiş harfi): bölüm başlıkları BÜYÜK HARFLE ("KASIM MAKARASI", "KUTULAR"), kare sayaçları (0214), ay adları (KAS), sayılar (×24, '26). Kimliğin sesi budur.
- **Inter**: geri kalan her şey — video adı, açıklama, düğme, ayarlar.
- Türkçe büyük harfe dikkat: "i" → "İ" (GALERİREELS, KASIM, EKİ). Kotlin'de `uppercase(Locale("tr"))`.
- Sayaçlar dört hanelidir ve sıfırla doldurulur: 0001, 0214, 1284.
- Fontlar uygulamaya gömülür (res/font), internet gerekmez.

## Layout

- Kenar boşluğu iki yanda 20 dp; içerik her zaman ortalı. Yıl şeridi içeriğe yer ayırmaz: yalnızca kaydırırken (ve kaydırma bittikten ~1,5 sn sonrasına kadar) içeriğin üstünde belirir, sonra kaybolur.
- Ana ekran sırası: başlık (logo, ara, ayarlar) → medya seçici (VİDEO · FOTO · HEPSİ) → gerekirse uyarı şeridi → 20 Aralık–15 Ocak arası **yıl özeti kutusu** → **Kaldığın yer** → son izlediklerin sırası → **Bu ay** kutusu (kehribar zemin; izleme süresi + video sayısı; dokununca Aylık özet) ve yanında temizlik kutusu (yalnızca boşaltılacak yer varsa, yoksa Bu ay tam genişlik) → ay sayacı → **ay / tarihte bugün makarası** → **En çok sarılanlar** → **Kutular** (önce Tüm videolar, Favoriler, Beğendiklerin; sonra klasörler).
- Alt menü yüzer: Makara · Akış · Listeler · Sen. Seçili sekmenin **adı yazar**, diğerleri yalnız simgedir (Arda, 2026-12-24). Akış sekme değildir, oynatıcıyı açar; adı hiç yazmaz. Sayfa sonunda 110 dp boşluk bırak ki içerik menünün altında kalmasın.
- "Sen" sekmesi: aylık özet, başarımlar, izleme süresi.
- Dokunma alanı en az 44 dp.

## Elevation & Depth

Derinlik gölgeyle değil **katmanla** verilir: zemin → kare zemini → kehribar. Tek gölge yüzen alt menüdedir (aşağı doğru yumuşak, koyu). Bulanıklık (blur) ve cam efekti yok — eski telefonlarda akıcılığı bozar.

## Shapes

- Film kareleri neredeyse köşelidir (2 px); kartlar 6 px; mozaik kutuları 8 px; menü kutuları 12 px; oynatıcı düğmeleri 18 px; alttan gelen kartın üst köşeleri 24 px; alt menü ve hap düğmeler tam yuvarlak.
- **Film delikleri** (12×8 dp, 2 px köşe, zemin renginde) yalnızca iki yerde: "Kaldığın yer" kartı ve ay makarası şeridi. Başka hiçbir yerde kullanılmaz; tekrarlanırsa retro/kitsch olur.
- Film kutusu (klasör): 2 sütunlu katmanlı kart (K4) — üstte 6 dp taşan ikinci kare çıkıntısı (koleksiyonlarda kehribar kenarlı koyu kehribar, klasörlerde kutu kenarı), önde 16:10 kapak, altta ince çizgiyle ayrılmış ad + sıfır dolgulu sayaç.

## Components

- **Medya seçici**: kutu yok. Big Shoulders 24 sp yazı + yanında 14 sp sayı; seçili krem, diğerleri sönük. 3 dp kehribar çizgi seçilen yazının altına 180 ms'de kayar. Dokunma yüksekliği 48 dp. Seçici kutulu sekmeye dönmez: ekranda zaten yeterince kehribar blok var.
- **Yıl özeti kutusu**: ana ekranda ve Sen sekmesinde aynı kutu. Kutu kenarı zemini, 1 dp kehribar çerçeve, üstte kart sayısı kadar 3 dp parça (ilki kehribar), kehribar başlık, sağda yılın en çok izlenen üç karesi yelpaze gibi.
- **Kaldığın yer kartı**: üst ve alt sırada film delikleri, ortada videonun karesi, altında 4 dp kehribar ilerleme; altında video adı + "Devam et". Sayaç üst etikette: "KALDIĞIN YER · KARE 0214".
- **Makara şeridi**: yatay kayar, her karenin sol üstünde kehribar numara, sağ altında süre.
- **En çok sarılanlar**: 3 sütunlu yoğun ızgara; kutu boyutu izlenme sayısına göre (en çok izlenen 2×2, sonra 1×2 / 2×1, gerisi 1×1). 10+ izlenende "×24" büyük ve kehribar.
- **Yıl şeridi**: sağ kenarda yüzen dikey hap ('26 '25 …), %92 opak kare zemini + gölge; yalnızca kaydırırken görünür; aktif yıl kehribar; dokununca Tüm videolar o yıldan açılır.
- **Oynatıcı**: üst çubukta geri · sayaç "0214 / 1284" (geçerli kare kehribar, Big Shoulders; altında klasör adı BÜYÜK HARF) · tam ekran · ⋮. Sağ sütunda Beğen (aktifken kehribar dolu, altında toplam "×N"; 0 ise yok), Paylaş (kutudan çıkan ok), Hız (1×; 1× değilse kehribar), Kilit; düğmeler 46 dp (simge 21 dp), köşe 18 dp, aralık 10 dp, zemin perde. Favori sütunda değil: ⋮ menüsünde ve alt bilgide ★ işaretiyle. Alt bilgi üç satır: tarih + saat (Inter SemiBold); "★ Favori · 12. kez izliyorsun" (ilk izlemede "İlk kez izliyorsun"); yalnız bir durum açıkken Sessiz / %200 / Uyku / A-B (küçük simge + metin, emoji yok). ⋮ menüsü ayrı maddede.
- **⋮ menüsü**: alttan gelen kart (üst köşe 24 dp, kare zemini, arkada %42 karartma). Sırası: aç/kapa kutuları (Favori · Sessiz · %200 · Pencere; açık olan kehribar, dokununca menü açık kalır) → sütuna sığmayan düğmeler → durumu sağında yazan satırlar (Sıra, Beğeniler, Uyku zamanlayıcısı, A-B tekrar; bir şey açıksa durumu kehribar) → iki sütun iş kutuları (Listeye ekle, Kırp / sıkıştır, Kareyi kaydet, Video bilgisi) → en altta Silme modu. Kırmızı yalnızca silme simgesinin zeminindedir. Alt listeler ikinci bir menü açmaz, aynı kartın içinde yandan gelir. Fotoğrafta yalnızca Favori · Listeye ekle · Bilgi kutuları ile Sıra ve Beğeniler kalır. Kart kendi penceresini açmaz (tam ekranda sistem çubukları geri gelmesin).
- **Ayarlar**: satırlar doğrudan zemin üstünde; kart yalnızca kayıt klasörü için. Bölüm adı Big Shoulders 24. Aç/kapa: satırın tamamı dokunulur, sağda 48×28 anahtar (açık: koyu kehribar yol, kehribar topuz). Seçim: yan yana yazılar, seçilenin altına kayan kehribar çizgi (medya seçicisiyle aynı). Kenara basılı tutma, videonun üstünde %25'lik bölgelere dokunularak ayarlanır. Açıklamalar tek cümle.
- **İlerleme çubuğu**: dinlenirken 10 dp yüksekliğinde 12 parçalı ince şerit (izlenen kısım kehribar, kalan %28 krem); 3 dp kehribar oynatma çizgisi. Parmakla sarılırken şerit 24 dp'ye kalınlaşır, üstünde tek önizleme karesi + süre ("02:14 / 05:40") gösterir, bırakınca küçülür. Çok kare çıkarılmaz: eski telefonda takılır.
- **Sıradaki hapı**: en altta ortada, 30 dp yükseklikte hap (dokunma alanı 44 dp). Kapalıyken "Sıradaki ↑ 0215 · 0:42" sönük kenarlı; açıkken "Otomatik ↑ 0215 · 0:42" kehribar kenar ve oklu. Dokununca otomatik geçiş açılıp kapanır ve kısa bir bilgi baloncuğu çıkar. Elle açılan ya da kaydırılan fotoğraf kendi geçmediği için hap orada "Sıradaki" yazar; dokununca akış o fotoğraftan başlar. Sıradaki fotoğrafsa süre yazılmaz; son karede ve silme modunda hap gizlenir.
- **Oynatıcı ölçü durumları**: düzen ekranın değil pencerenin yüksekliğine bakar. Normal (≥ 560 dp): düğme 46 dp, aralık 10 dp, hap altta ortada. Sıkışık (360–559 dp; yatay, yarım ekran): düğme 44 dp, aralık 8 dp, hap alt bilginin 3. satırı olur, üst çubuk 48 dp. Çok sıkışık (< 360 dp): sıkışık + beğeni sayısı ve 2.–3. bilgi satırı gizli. Sütun sığdırma sırası: Sil (silme modunda) → Beğen → Paylaş → Hız → Kilit; sığmayanlar sondan başlayarak ⋮'ye düşer, Beğen asla düşmez.
- **Hareket ipuçları** (3 kartlık tanıtımın yerine, 2.6): ilk açılışta izinden sonra doğrudan ilk video oynar. İlk üç videoda birer ipucu: yukarı kaydır (ok + parmak izi), çift dokun (kalp), sağ kenara basılı tut (2×). Kehribar daire + %72 perde üstünde tek cümle; dokunuşu tutmaz, hareket yapılınca ya da 8 saniyede söner, bir daha çıkmaz. Eski kullanıcı ve yedeğini geri yükleyen görmez.
- **BUGÜN makarası**: ay düğmelerinin ilki, her gün dolu. Önce geçmiş yıllarda bu hafta çekilenler, sonra "Senin için"den seçilenlerle 10 kare; başlığın altında tek satır sönük açıklama. Yalnız anı varsa başlık "TARİHTE BUGÜN MAKARASI" kalır.
- **Sen sekmesi (Karanlık Oda)**: üstte Yıl özeti (sezonunda) ve Bu ay kehribar kutusu; altında düz kutu yığını yerine zemin üstünde ince 1 dp çizgiyle ayrılmış editoryal satırlar (Başarımlar, Temizlik, Ayarlar) ve sağda `Big Shoulders` sayaçları (`05/08`, kurtarılabilir boyut).
- **Listeler sekmesi (Makara Şeridi)**: her liste zemin üstünde ince çizgiyle ayrılır; üstte liste adı, toplam süre/boyut, sağda sıfır dolgulu kehribar sayaç ve ⋮ düğmesi; altında 4'lü yatay kare şeridi (4'ten fazla öğede son kare `+N`).
- **Arama**: çerçevesiz, odaklanınca ya da yazı varken 2 dp kehribar alt çizgili arama satırı; altında medya seçiciyle aynı alt çizgili sıralama sekmeleri.
- **Temizlik kartı (İzleme Odası)**: alttan gelen Makara kartı; üstte İzlenmeyen (kehribar) + Kopyalar (surface-high) bento ikilisi, altında akıllı kategori etiketleri (`FlowRow`).
- **Güncelleme notları**: `AlertDialog` yerine alttan gelen Makara kartı; üstte kehribar `vX.Y` rozeti + sürüm başlığı, ortada `01 / 02 / 03` numaralı ince çizgili liste, altta tam genişlik kehribar "Güncellemeyi indir" ve sakin "Şimdilik geç".
- **Ana ekran widget'ı (4×2)**: Makara siyahı + 1 dp çizgi zemin; üstte "BUGÜNÜN MAKARASI" + kare sayısı + kehribar oynat düğmesi, altta günün ilk 3 karesi. Dokununca doğrudan Bugünün Makarası açılır.

## Motion

- Yalnızca kaydırma, ölçek ve saydamlık canlandırılır; hepsi çizim aşamasında (`graphicsLayer { }`, `drawBehind`). Boyut, dolgu, ağırlık canlandırılmaz: her karede yeniden yerleşim eski telefonu takar.
- Tek eğri: `MakaraEase` (hızlı başlar, yumuşak durur). Açılışta kendiliğinden oynayan hareket yok; her hareket bir dokunuşun cevabıdır. Tek istisna hareket ipuçları: gösterdikleri hareketi iki kez yapıp dururlar (hafif modda hiç oynamazlar).
- **Alt menü**: kehribar kutu yeni sekmeye kayar (320 ms), adı içinde belirir (160 ms).
- **Film sarma**: ay ya da medya modu değişince yeni film düğmelerin yönünden sarılır (440 ms). Şerit kaydıkça delikler filmle birlikte kayar.
- **Karesinden açılma**: ana ekranda dokunulan kare büyüyüp oynatıcıdaki yerine oturur (340 ms), aynı videodan çıkınca karesine döner (280 ms). Ana ekran kaldığı yerden devam eder; kare ekranda değilse video yerinde söner. Oynatıcı hareketin son %3'ünde hazırlanır ki ağır kare görünmesin.
- **Sarılanlar**: izledikçe sırası değişen kutu eski yerinden yenisine kayar (480 ms).
- **Alttan gelen kart**: 340 ms açılır, 240 ms kapanır, parmakla aşağı çekilir.
- **Hafif mod** (az bellekli telefon, pil tasarrufu, animasyonlar kapalı; `rememberLightMotion`): büyük kaymaların yerine 120–140 ms saydamlık geçişi, mozaik yerinde değişir.

## Do's and Don'ts

- Do: kehribarı az kullan; sayıları Big Shoulders ile, sıfır dolgulu yaz.
- Do: her yeni ekranı önce bu dosyaya göre tasarla; görünüş değişirse önce bu dosyayı güncelle.
- Do: akıcılığı Arda'nın vivo'sunda release build ile ölç.
- Don't: gradyan zemin, cam/bulanıklık, emoji, Instagram/Google Fotoğraflar'a benzeyen öğe.
- Don't: film deliğini kart, ayar veya menüde kullanma.
- Don't: açık tema renkleri ekleme (2.0 tek koyu tema).
