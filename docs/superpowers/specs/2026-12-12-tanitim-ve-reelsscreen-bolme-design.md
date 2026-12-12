# Kısa tanıtım + ReelsScreen.kt'nin bölünmesi

Tarih: 2026-12-12 · Durum: Arda sohbette onayladı (2026-12-12) · Görsel kaynak: Design tuvali "GaleriReels 2.0 Kimlik Taslakları" › Tanıtım (0002 bugün yeniden yazıldı) · Üst tasarım: `2026-11-26-v2-makara-kimlik-design.md` aşama 3 ve 4

## Neden

- **Tanıtım:** uygulamayı ilk kez açan biri hareketleri (çift dokun, basılı tut, kaydır) kendi kendine bulamıyor. Arda: "uygulamayı ilk defa açan birisi için olsun".
- **Bölme:** yeni oynatıcı (aşama 4) üst çubuğa, sağ sütuna, alt bilgiye ve ilerleme çubuğuna dokunacak. Bunlar oynatma ve hareket koduyla birlikte 2988 satırlık tek dosyada. Önce bölünürse yeniden tasarım yalnız görünüm dosyalarına dokunur, oynatma bozulma riski düşer.
- Sıra (Arda): tanıtım + bölme → yeni oynatıcı → İngilizce ekran görüntüleri → Reddit. Reddit yeni oynatıcıyı bekler.

## Hedefler

- İlk açılışta 3 kart, her zaman "Geç", son kartta "Başla". Bir kez gösterilir, tekrar açma düğmesi yok (Arda, telefon testinden sonra: "bi daha çıkmasın").
- `ReelsScreen.kt` konu konu dosyalara ayrılır; **davranış birebir aynı kalır**.

## Hedef olmayanlar

- Oynatıcının görünüşü değişmez (o aşama 4, ayrı oturum).
- `ReelsScreen` ana fonksiyonunun içi (durum, ~990 satır) bu işte parçalanmaz; yalnız üst düzey fonksiyonlar taşınır.
- Yeni hareket ya da ayar eklenmez.

## Kesinlikle olmaması gerekenler

- Uygulamayı güncelleyen eski kullanıcıya tanıtımın çıkması (o kişi ilk kez açmıyor).
- Bölme sırasında herhangi bir davranışın, hareketin ya da oynatma akışının değişmesi.
- Akıcılık kaybı (tanıtım yalnız ilk açılışta çizilir; oynatıcı yoluna iş eklenmez).

## Yaklaşımlar

| Konu | Seçenekler | Seçilen |
|---|---|---|
| Tanıtım ne zaman | (a) kurulum adımlarından sonra, ana ekrandan önce · (b) ilk oynatıcı açılışında üstüne bindirme | (a): tuvaldeki tam ekran kart tasarımı buna göre; oynatıcıya iş eklemez |
| Eski kullanıcı | (a) güncellemede de göster · (b) yalnız ilk kurulum | (b): Arda'nın isteği; kurulumu çoktan bitirmiş kullanıcıda bayrak otomatik "görüldü" olur |
| Bölme biçimi | (a) yalnız üst düzey fonksiyonları dosyalara taşı · (b) ana fonksiyonu da durum sınıflarına ayır | (a): davranış riski en düşük; aşama 4'ün ihtiyacı görünüm parçalarının ayrı olması |

## Kararlaşanlar

**Kartlar** (tuval › Tanıtım):

| Kart | Başlık | Metin | Düğme | Çizim |
|---|---|---|---|---|
| 0001 | YUKARI KAYDIR, SIRADAKİ GELSİN | Klasörlerin film şeridi gibi akar. Her kaydırmada bir sonraki kare. | İleri | telefon + yukarı ok |
| 0002 | ÇİFT DOKUN, BASILI TUT | Çift dokun, beğen. Sağ kenara basılı tut, 2 kat hızlı izle; sol kenar geri sarar. Ortaya basılı tut, düğmeler gizlensin. | İleri | ortada kalp halkası, sağ kenarda 2×, solda geri sar |
| 0003 | ÇOK İZLEDİĞİN BÜYÜR | Sevdiğin videolar makarada büyür, yarım kalanlar seni kaldığın yerde bekler. | Başla | telefon (0001 ile aynı iskelet) |

0002 eski metni ("Kenardan kaydır, sesi ayarla") kaldırıldı: kenardan ses/parlaklık bugün yalnız tam ekranda çalışıyor, dikey izlemede kenar kaydırması sıradaki videoya geçiyor. Yeni metindeki hareketler varsayılan ayarlarla dikey modda çalışanlar (sol kenar = geri sar, sağ kenar = 2×, `StatsStore` varsayılanları).

**Bölme** (hepsi `ui` paketinde; dosya içinde kalan `private`, başka dosyadan çağrılan `internal` olur):

- `ReelsScreen.kt`: `ReelsScreen` + yalnız onun kullandığı yardımcılar
- `ReelPage.kt`: `ReelPage`
- `ReelsChrome.kt`: üst çubuk, sağ sütun + düğmesi, alt bilgi, avatar, ilerleme çubuğu, oynat simgesi, hata kutusu (aşama 4'ün dokunacağı dosya)
- `ReelsGestures.kt`: tam ekran hareketleri, yakınlaştırma ve ses yükseltme hesapları + sabitleri
- `ReelsIndicators.kt`: ses/parlaklık/yükseltme göstergeleri, kilit katmanı, sarma ve kalp patlaması, kare adımı
- `ReelsDeleteMode.kt`: silme modu başlığı, zemini, alt çubuğu
- `ReelsDialogs.kt`: video bilgisi, beğeni kaldırma öğeleri
- `VideoSurfaces.kt`: Exo/VLC yüzeyleri

## Yapımcıya kalanlar

Kart geçiş animasyonu, kart çizimlerinin Compose'daki ayrıntısı, İngilizce metinler, tanıtım bayrağının adı, yardımcı fonksiyonların hangi dosyada kalacağı (tek kullanıcısının yanına), commit bölümü.

## Doğrulama

- Bölme: `testDebugUnitTest` geçer, release derlenir; telefonda kısa kontrol (kaydır, çift dokun, basılı tut, tam ekran ses/parlaklık, silme modu, kilit).
- Tanıtım: temiz kurulumda (emülatör) kartlar çıkar, "Geç" ve "Başla" ana ekrana götürür, ikinci açılışta çıkmaz; Ayarlar'dan tekrar açılır; telefondaki (eski kullanıcı) kurulumda çıkmaz.
