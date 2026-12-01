# Reels içinden silme modu — plan

Normal kaydırırken silinecek bir video çıkınca Temizlik'e gidip onu yeniden aramak gerekmesin.

## Tasarım (seçenek A)
- Giriş ⋮ menüsünün **ilk satırı** "Silme modu" (12-01 kararı: üst bar sade kalsın; en üstte olduğu için gömülmez).
  Basınca **aynı videoda kalınır**, o klasörde silme modu açılır.
- Mod açıkken üstte kırmızı şerit: "Silme modu · ← kaydır = işaretle · ✕" (✕ ve geri tuşu moddan çıkarır).
  Filtre çipine basınca ekrandaki video başta kalır, filtreye uyanlar arkasından gelir.
- Mod açıkken bugünkü Temizlik davranışı: sola kaydır = işaretle, alttaki `CleanupBar` ile geri al
  veya tek onayla sil.
- Mod kapatılırken işaretli video varsa "Silinsin mi?" sorulur.
- Mod içinde filtre çipleri: **10 sn'den kısa**, **hiç izlenmemiş**, **en çok yer kaplayan**.
- Beğenilen / favori videolar klasör modunda görünür ama işaretlenirken uyarı çıkar.
- Ana ekrandaki Temizlik kartı aynen kalır.

## Bugünkü kod (başlangıç noktası)
- `ReelsScreen.kt`: `cleanup = album.id == Album.CLEANUP`; `onDelete` sadece `cleanup` iken dolu,
  `CleanupBar` da öyle. → Bu koşul `cleanup || deleteMode` olacak.
- `GalleryViewModel.openCleanup()`: ayrı `Album.CLEANUP` akışı (önce izlenmemiş, sonra en büyük).

## Yapılacaklar
- [x] Plan (bu dosya)
- [x] `deleteMode` durumu + ⋮ menüsü girişi + kırmızı şerit; mod açıkken kaydırıp işaretleme ve `CleanupBar`
  normal klasörde çalışır
- [x] Moddan çıkarken "Silinsin mi?" onayı
- [x] Beğeni / favori işaretlenirken uyarı
- [x] Filtre çipleri (10 sn'den kısa, hiç izlenmemiş, en çok yer kaplayan)
- [x] Telefonda test (12-01, test kopyalarıyla)
- [ ] README / CHANGELOG güncelle, sürüm yayınla
