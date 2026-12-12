# Tanıtım + ReelsScreen bölme — Uygulama planı

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** `ReelsScreen.kt`'yi davranış değiştirmeden dosyalara bölmek, sonra ilk açılışa 3 kartlık tanıtım eklemek.

**Architecture:** Bölme bir Node betiğiyle yapılır: üst düzey bildirimler (önlerindeki KDoc/annotation satırlarıyla) satır satır yeni dosyalara taşınır, gövdeler değişmez; yalnız derleyicinin istediği `private` → `internal` olur. Tanıtım ayrı bir Compose ekranıdır; `GaleriReelsApp`'in kurulum `when` zincirinde medya türü sorusundan hemen sonra gelir.

**Tech Stack:** Kotlin, Jetpack Compose (foundation `HorizontalPager`), SharedPreferences (`StatsStore`), JUnit; Node 24 (betik).

**Spec:** `docs/superpowers/specs/2026-12-12-tanitim-ve-reelsscreen-bolme-design.md`

## Global Constraints

- Paket: `com.celtikarda.galerireels.ui`; derleme `JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"`.
- Bölmede davranış birebir aynı; gövde metni değişmez.
- Tanıtım yalnız ilk kurulumda; güncelleyen ya da yedekten geri yükleyen kullanıcıya çıkmaz.
- Metinler TR (`values-tr`) + EN (`values`); kart metinleri spec'teki tablodan birebir.
- Renk/yazı: `Makara` token'ları (`DESIGN.md` › tutorial-card); emoji yok, cam/bulanıklık yok.
- Telefon testinde ses ayarına dokunulmaz; her adb girdisinden önce arama durumu + ön plan uygulaması kontrol edilir.

## Review Focus

1. Uygulamayı güncelleyen eski kullanıcı → tanıtım görmez (Task 2 testi `initialTutorialSeen(false, true) == true`).
2. Yeniden kurup yedek klasörünü seçen kullanıcı → geri yükleme bayrağı da işaretler, tanıtım çıkmaz (Task 2, emülatörde elle).
3. İlk açılışta tanıtımda geri tuşu → "Geç" gibi davranır, uygulama kapanmaz ve tanıtım bir daha çıkmaz (Task 2, elle).
4. Büyük yazı tipi / küçük ekran → başlık ve metin kesilmez, düğmeler görünür kalır (Task 2, emülatörde yazı 1.3×).
5. Bölmeden sonra tam ekran hareketleri, kilit, silme modu ve PiP aynı çalışır (Task 1, telefonda kısa kontrol).

---

### Task 1: ReelsScreen.kt'yi böl (yalnız taşıma)

**Files:**
- Create: `ui/ReelPage.kt`, `ui/ReelsChrome.kt`, `ui/ReelsGestures.kt`, `ui/ReelsIndicators.kt`, `ui/ReelsDeleteMode.kt`, `ui/ReelsDialogs.kt`, `ui/VideoSurfaces.kt`
- Modify: `ui/ReelsScreen.kt` (yalnız `ReelsScreen` + kendi yardımcıları kalır)
- Script: scratchpad'de `split-reels.mjs` (repoya girmez)

**Interfaces:**
- Produces: aynı fonksiyon adları ve imzaları; dosyalar arası çağrılanlar `internal`. Aşama 4 yalnız `ReelsChrome.kt`'ye dokunacak.

Dağılım (spec'teki liste):
- `ReelPage.kt`: `ReelPage`
- `ReelsChrome.kt`: `BottomInfo`, `Avatar`, `ActionRail`, `RailButton`, `speedOptions`, `sleepOptions`, `PlayIcon`, `ErrorBox`, `TopBar`, `VideoProgress`, `formatSpeed`, `textShadow`
- `ReelsGestures.kt`: `fullscreenGestures`, `ADJUST_EDGE_FRACTION`, `BOOST_DETENT`, `BOOST_KEY_STEPS`, `boostKeyUp`, `boostKeyDown`, `fillScale`, `zoomDelta`, `snapZoom`
- `ReelsIndicators.kt`: `HeartBurst`, `BoostKeyIndicator`, `AdjustIndicator`, `LockOverlay`, `FrameStepButtons`, `SeekBurst`
- `ReelsDeleteMode.kt`: `DeleteBackdrop`, `DeleteModeHeader`, `CleanupBar`
- `ReelsDialogs.kt`: `VideoInfoDialog`, `InfoRow`, `LikeRemovalItems`
- `VideoSurfaces.kt`: `VideoSurface`, `ExoSurface`, `ExoTexture`, `VlcSurface`
- `ReelsScreen.kt`: geri kalan her şey (`ReelsScreen`, `AUTO_ADVANCE_SLIDE_MS`, `PHOTO_DWELL_MS`, `PIP_*`, `pipAction`, `systemBrightness`, `resetBrightness`, `shareVideo`)

- [ ] **Step 1: Başlangıç** — `./gradlew testDebugUnitTest assembleDebug` → BUILD SUCCESSFUL (bölmeden önceki durum).
- [ ] **Step 2: Betiği yaz ve çalıştır** — üst düzey bildirimi `^(private |internal )?(const val|val|fun|class|enum class|data class|object)` ile bulur; bir parça, bildirimin üstündeki bitişik `/**`, ` *`, `//`, `@` satırlarıyla başlar. Haritada olmayan bir bildirim varsa betik durur ve adını yazar. Her yeni dosya: paket satırı + orijinal import bloğu + parçalar (orijinal sırada). Sonra kullanılmayan importları ayıkla (basit ad gövdede geçmiyorsa sil; `getValue`/`setValue` dosyada ` by ` varsa kalır).
- [ ] **Step 3: Eşitlik kontrolü** — betik, yeni dosyalardaki bildirim parçalarının (`internal`→`private` normalize edilerek) orijinal parçalarla birebir aynı olduğunu ve hiçbirinin kaybolmadığını doğrular → "OK: N parça".
- [ ] **Step 4: Derle** — `./gradlew assembleDebug`; "Cannot access 'X': it is private in file" hataları için yalnız o bildirimin `private`'ını `internal` yap; eksik import hatası için importu ekle. Tekrar → BUILD SUCCESSFUL.
- [ ] **Step 5: Testler** — `./gradlew testDebugUnitTest` → tümü geçer (`BoostKeyTest`, `VideoZoomTest` dahil).
- [ ] **Step 6: Commit** — `git add app/src/main/java/com/celtikarda/galerireels/ui/` · `Player: split ReelsScreen.kt into files (move only, no behavior change)`

### Task 2: İlk açılış tanıtımı

**Files:**
- Modify: `StatsStore.kt` (bayrak), `ui/GaleriReelsApp.kt` (yönlendirme + `showTutorial`), `ui/SettingsScreen.kt` (satır), `res/values/strings.xml`, `res/values-tr/strings.xml`
- Create: `ui/TutorialScreen.kt`
- Test: `app/src/test/java/com/celtikarda/galerireels/ui/TutorialTest.kt`

**Interfaces:**
- `internal fun initialTutorialSeen(stored: Boolean, mediaModeAsked: Boolean): Boolean` (`StatsStore.kt`, üst düzey)
- `StatsStore.tutorialSeen: Boolean` (`mutableStateOf`, `private set`), `StatsStore.markTutorialSeen()`; anahtar `KEY_TUTORIAL_SEEN = "tutorial_seen"`
- `internal enum class TutorialArt { SWIPE, TAP, GROW }`, `internal data class TutorialCard(val number: String, @StringRes val title: Int, @StringRes val body: Int, val art: TutorialArt)`, `internal val tutorialCards: List<TutorialCard>`
- `@Composable fun TutorialScreen(onDone: () -> Unit)`
- `SettingsScreen(..., onShowTutorial: () -> Unit)`

- [ ] **Step 1: Failing test** — `TutorialTest`:
  - `initialTutorialSeen(false, false)` → `false` (yeni kullanıcı)
  - `initialTutorialSeen(false, true)` → `true` (güncelleyen kullanıcı)
  - `initialTutorialSeen(true, false)` → `true`
  - `tutorialCards.map { it.number }` → `listOf("0001", "0002", "0003")`; `tutorialCards.map { it.art }` → `listOf(SWIPE, TAP, GROW)`
- [ ] **Step 2: Çalıştır** — `./gradlew testDebugUnitTest --tests "*TutorialTest"` → derleme hatası (tanımsız).
- [ ] **Step 3: Bayrak** — `StatsStore`: `tutorialSeen` başlangıcı `initialTutorialSeen(prefs.getBoolean(KEY_TUTORIAL_SEEN, false), mediaModeAsked)`; `markTutorialSeen()` hem durumu hem prefs'i yazar; yedekten geri yükleme bloğunda (`!mediaModeAsked && saved.mediaMode != null`) `markTutorialSeen()` de çağrılır.
- [ ] **Step 4: Ekran** — `TutorialScreen`: `HorizontalPager` (3 sayfa), üstte Big Shoulders "0001 / 0003" (sayı kehribar) + "Geç"; çizim kutusu (`surface` zemin, 8 dp köşe; SWIPE: telefon + yukarı ok, TAP: ortada kalp halkası + sağda "2×" + solda geri sar, GROW: telefon içinde biri büyük karolar); başlık `display-lg`, metin `on-surface-soft`; altta noktalar + kehribar düğme ("İleri" → sonraki sayfa, son sayfada "Başla" → `onDone`). `BackHandler { onDone() }`. Dar ekranda içerik dikey kayar, düğme satırı sabit.
- [ ] **Step 5: Metinler** — anahtarlar `tutorial_skip`, `tutorial_next`, `tutorial_start`, `tutorial_1_title`…`tutorial_3_body`, `show_tutorial_again`. TR spec tablosundan birebir. EN: "SWIPE UP FOR THE NEXT ONE" / "Your folders roll like a film strip. Every swipe brings the next frame." · "DOUBLE TAP, PRESS AND HOLD" / "Double tap to like. Hold the right edge to watch at 2x; the left edge rewinds. Hold the middle to hide the buttons." · "WHAT YOU WATCH MOST GROWS" / "Videos you love grow on the reel, and unfinished ones wait for you where you left off." · Skip / Next / Start / "Show the intro again". TR Ayarlar: "Tanıtımı tekrar göster".
- [ ] **Step 6: Yönlendirme** — `GaleriReelsApp`: `var showTutorial by rememberSaveable { mutableStateOf(false) }`; `when` içinde `!vm.stats.mediaModeAsked` dalından hemen sonra `!vm.stats.tutorialSeen || showTutorial -> TutorialScreen(onDone = { vm.stats.markTutorialSeen(); showTutorial = false })`. `SettingsScreen`'e `onShowTutorial = { showTutorial = true }`; Ayarlar'da mevcut satır stiliyle "Tanıtımı tekrar göster" (bitince Ayarlar'a döner).
- [ ] **Step 7: Testler** — `./gradlew testDebugUnitTest` → tümü geçer.
- [ ] **Step 8: Emülatör** — GR_API36'ya temiz debug kurulum: izin → klasör → medya türü → 3 kart (ekran görüntüsü her kart); "Başla" → ana ekran; uygulamayı kapat-aç → tanıtım yok; Ayarlar › Tanıtımı tekrar göster → kartlar → Ayarlar'a dönüş; ilk açılışta geri tuşu = Geç; yazı boyutu 1.3× ile kart 2 kesilmiyor.
- [ ] **Step 9: Commit** — `Tutorial: three intro cards on first run, replay from Settings`

### Sonra (Arda ile)

- Telefonda release kurulum: tanıtım çıkmamalı (eski kullanıcı); Task 1 kısa kontrolü (kaydır, çift dokun, basılı tut, tam ekran ses/parlaklık, kilit, silme modu, PiP). Veri md5 öncesi/sonrası aynı.
- Push yalnız telefon kontrolünden sonra.
