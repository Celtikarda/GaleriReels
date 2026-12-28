# 2.6: hızlı açılış ve günün makarası

**Neden:** Arda: "uygulamada kullanıcıyı çeken bir şey yok, bir defa giren bir daha girmiyor" (27 Aralık).
Kodda görülen: ilk videodan önce 6 ekran ve izin penceresi var; ertesi gün çağıran tek şey, geçmiş
yıllarda tam o gün çekilmiş video varsa gelen bildirim. Kullanıcı ölçümü yok, sonuç koddan çıkarıldı.

**Hedef:** izinden sonra ilk video hemen oynasın; ana ekranda her gün yeni bir şey olsun.
**Hedef değil:** ana ekran düzenini değiştirmek (iki kez reddedildi), günlük seri / rozet (1.4'te çıkarıldı).

**Yaklaşımlar**
1. Kurulum ekranlarını kısaltmak: kolay, ama video yine beklenir.
2. **Seçilen (Arda onayladı): kurulumu ilk videodan sonraya bırakmak + BUGÜN makarasını her gün doldurmak.**
3. Yalnız bildirim eklemek: ilk dakikada giden kullanıcıya faydası yok.

**A. Hızlı açılış**
- İzin → "Senin için" sırasıyla ilk video. Video varsa Videolar, yoksa Fotoğraflar modu kendiliğinden seçilir.
- 3 tanıtım kartı kalkar. Yerine oynatıcıda her videoda bir ipucu: yukarı kaydır, çift dokun, sağ kenara basılı tut.
  İpucu yapılınca ya da birkaç saniyede kaybolur, dokunuşu engellemez, bir daha çıkmaz.
- Klasör ekranı, korunacak bir şey olunca (ilk beğeni ya da 10 izlenen video) ana ekrana dönünce bir kez çıkar.
  Önceki kurulumdan kalma yedek klasörü varsa ilk videodan önce sorulur: yoksa eski beğeniler kaybolmuş görünür.

**B. Günün makarası**
- BUGÜN düğmesi her gün dolu: önce "tarihte bugün" videoları, sonra "Senin için"den seçilenlerle 10 kare.
  Gün boyu aynı kalır, ertesi gün değişir, dünküler tekrar etmez. 3 dakikadan uzunlar seçilmez. 20'den az öğede doldurulmaz.
- Akşam 19.00 civarı en fazla bir bildirim; o gün uygulamaya girildiyse gelmez. Anı yoksa makara bildirimi
  girilmeyen 1., 3., 7. ve 14. günde gelir, sonra susar (her gün gelen bildirim uygulamayı sildirir).
  31 Aralık yıl özeti bildirimi yılda bir kez olduğu için bu kuralın dışında.
