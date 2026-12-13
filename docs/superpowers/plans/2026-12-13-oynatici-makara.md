# Oynatıcı · Makara görünümü — Uygulama planı

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reels oynatıcısının kabuğunu (üst çubuk, sağ sütun, alt bilgi, ilerleme, ⋮ menüsü) tuvaldeki B3 tasarımına geçirmek; her ekran boyunda düzgün durması.

**Architecture:** Kabuk ölçüsünü pencereden alır: `ReelsScreen` kökünde `BoxWithConstraints` + `WindowInsets.safeDrawing` → saf `PlayerMetrics` ve `RailFit` hesaplanır, aşağıya parametre olarak iner. ⋮ menüsü sayfadan ekran düzeyine (üst çubuğa) taşınır; bunun için sayfa başına kurulan ~30 lambda tek bir `ReelActions` sınıfında toplanır. Oynatma motoru ve hareketler değişmez.

**Tech Stack:** Kotlin, Jetpack Compose (Material3), JUnit4 JVM testleri (`TestStrings` ile kaynak metinleri), Gradle.

**Spec:** `docs/superpowers/specs/2026-12-13-oynatici-makara-design.md` (önce bunu oku), görünüm: Design tuvali "GaleriReels 2.0 Kimlik Taslakları" › B3 (açık/kapalı). Token'lar: `DESIGN.md`, `ui/Colors.kt` (`Makara`), `ui/Type.kt` (`MakaraType`, `MakaraFonts`), `ui/Shape.kt` (`MakaraShape`).

## Global Constraints

- Dal `ozellik/oynatici-makara`; **her görev kendi commit'i** (Arda: "bol commitli"), her commit derlenir ve testler geçer. Commit mesajı İngilizce, sonunda `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Derleme/test: `JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew testDebugUnitTest assembleDebug` (repo kökünde). Beklenen: `BUILD SUCCESSFUL`, 0 test hatası.
- Kabuk değişikliği: `ReelsPlayback.kt`, `VlcEngine.kt`, `ReelsGestures.kt`, `StatsStore.kt` davranışı değişmez (yalnız okunur).
- Renkler yalnız `Makara.*`; `Color.White`/`Color.Black` oynatıcı kabuğunda kullanılmaz (video zemini `Color.Black` kalabilir). Emoji yok (📷 ♫ 🔁 ☾). Bulanıklık yok.
- Sayılar Big Shoulders (`MakaraFonts.Display`), metin Inter. Türkçe büyük harf `String.upper()` (`MakaraParts.kt`).
- Her yeni metin hem `values/strings.xml` (EN) hem `values-tr/strings.xml` (TR).
- Sağ sütun düğmesi 52 dp (normal) / 44 dp (sıkışık), köşe `MakaraShape.Control` (18 dp), zemin `Makara.Black.copy(alpha = 0.55f)`.
- Ölçü durumları: yükseklik ≥ 560 dp NORMAL, 360–559 SIKIŞIK, < 360 ÇOK SIKIŞIK.

## Review Focus

1. **Yatay tam ekranda (≈360–411 dp yükseklik) silme modu**: Sil + 4 düğme sığmayabilir → düşen düğmeler ⋮'de görünmeli, hiçbir eylem kaybolmamalı (Görev 2 testi `deleteModeOnShortLandscapeOverflowsLockFirst`).
2. **Son kare ve tek videolu klasör**: hap gizlenmeli, sayaç `0001 / 0001` (Görev 2 `frameNumber` + Görev 9 `pillHiddenOnLastAndInDeleteMode`).
3. **İzlenme sayısının 1,5 sn sonra zıplaması**: ekrandaki sayı sabit kalmalı (Görev 2 `watchOrdinalIsStableAcrossTheCount`).
4. **Yazı boyutu 1,3 ve İngilizce**: satırlar kesilmemeli, metinler TR/EN eşleşmeli (Görev 3 `everyNewStringExistsInBothLanguages`; Görev 14 görsel kontrol).
5. **Çentik yanda (yatay) / 3 tuşlu gezinme**: düğmeler sistem alanının altında kalmamalı (Görev 6 `safeDrawing`; Görev 14 görsel kontrol).

---

### Görev 1: DESIGN.md güncellemesi

**Files:**
- Modify: `DESIGN.md` (Layout > "Oynatıcı" ve "İlerleme çubuğu" maddeleri, yeni "Sıradaki hapı" ve "Ölçü durumları" maddeleri)

- [ ] **Step 1:** "Oynatıcı" maddesini spec'teki B3'e göre yeniden yaz: üst çubuk (geri · sayaç + klasör · tam ekran · ⋮), sağ sütun Beğen (×N) / Paylaş / Hız / Kilit, alt bilgi 3 satır, ⋮ içeriği.
- [ ] **Step 2:** "İlerleme çubuğu" maddesinde "film şeridine büyür ve kare önizlemesi" → "şerit 24 dp'ye kalınlaşır, üstünde tek önizleme karesi + süre (çok kare çıkarılmaz: eski telefonda takılır)".
- [ ] **Step 3:** Yeni madde "Sıradaki hapı" (kapalı/açık görünüşü, dokununca otomatik geçiş) ve "Oynatıcı ölçü durumları" (spec'teki tablo, sütun sığdırma sırası).
- [ ] **Step 4:** `designmd lint DESIGN.md` (Windows alias; yoksa atla ve commit mesajına yaz). Beklenen: hata yok.
- [ ] **Step 5: Commit** `git commit -am "Design: player rules for the Makara player"`

### Görev 2: Ölçü ve sütun hesapları (saf fonksiyonlar)

**Files:**
- Create: `app/src/main/java/com/celtikarda/galerireels/ui/PlayerLayout.kt`
- Test: `app/src/test/java/com/celtikarda/galerireels/ui/PlayerLayoutTest.kt`

**Interfaces:**
- Produces:
  - `enum class PlayerDensity { REGULAR, COMPACT, TIGHT }`
  - `fun playerDensity(heightDp: Float): PlayerDensity`
  - `data class PlayerMetrics(val density: PlayerDensity, val buttonDp: Int, val gapDp: Int, val topBarDp: Int, val bottomAreaDp: Int, val showLikeCount: Boolean, val showDetailLines: Boolean, val pillInInfo: Boolean)`
  - `fun playerMetrics(density: PlayerDensity): PlayerMetrics` — REGULAR (52, 14, 56, 150, true, true, false), COMPACT (44, 8, 48, 64, true, true, true), TIGHT (44, 8, 48, 56, false, false, true)
  - `enum class RailAction { DELETE, LIKE, SHARE, SPEED, LOCK }`
  - `fun railActions(isPhoto: Boolean, deleting: Boolean): List<RailAction>` — sıra DELETE (silme modunda), LIKE, SHARE, SPEED (yalnız video), LOCK
  - `data class RailFit(val shown: List<RailAction>, val overflow: List<RailAction>)`
  - `fun fitRail(actions: List<RailAction>, availableDp: Float, m: PlayerMetrics): RailFit` — yükseklik = n·buttonDp + (n−1)·gapDp + (LIKE varsa ve showLikeCount ise 17); sığana kadar sondan düşür; **DELETE ve LIKE asla düşmez**; `overflow` düşenler, orijinal sırada
  - `fun railBudgetDp(heightDp: Float, topInsetDp: Float, bottomInsetDp: Float, m: PlayerMetrics): Float = heightDp - topInsetDp - bottomInsetDp - m.topBarDp - m.bottomAreaDp - 16f`
  - `fun frameNumber(n: Int): String` — 4 haneye sıfır dolgu, daha uzunsa olduğu gibi
  - `fun watchOrdinal(views: Int, countedNow: Boolean): Int = if (countedNow) views else views + 1`

- [ ] **Step 1: Failing tests** (`PlayerLayoutTest`):
  - `densityThresholds`: `playerDensity(917f)`=REGULAR, `560f`=REGULAR, `559f`=COMPACT, `360f`=COMPACT, `359f`=TIGHT
  - `photoRailHasNoSpeed`: `railActions(isPhoto = true, deleting = false)` == `[LIKE, SHARE, LOCK]`; video == `[LIKE, SHARE, SPEED, LOCK]`; video + deleting == `[DELETE, LIKE, SHARE, SPEED, LOCK]`
  - `phonePortraitFitsEverything`: `fitRail(railActions(false, true), railBudgetDp(917f, 24f, 48f, playerMetrics(REGULAR)), playerMetrics(REGULAR)).overflow` boş
  - `deleteModeOnShortLandscapeOverflowsLockFirst`: m = COMPACT, `fitRail(railActions(false, true), 240f, m)` → shown `[DELETE, LIKE, SHARE, SPEED]`, overflow `[LOCK]`
  - `tightNeverDropsLikeOrDelete`: `fitRail(railActions(false, true), 50f, playerMetrics(TIGHT)).shown` == `[DELETE, LIKE]`
  - `frameNumberPads`: 1→"0001", 214→"0214", 1284→"1284", 12345→"12345"
  - `watchOrdinalIsStableAcrossTheCount`: açılışta views=11 sayılmadı → 12; sayıldıktan sonra views=12, countedNow=true → 12; ilk izleme views=0 → 1
- [ ] **Step 2:** `./gradlew testDebugUnitTest --tests "*PlayerLayoutTest"` → derleme hatası (fonksiyonlar yok).
- [ ] **Step 3:** `PlayerLayout.kt`'yi yukarıdaki imzalarla yaz (Compose bağımlılığı yok, saf Kotlin).
- [ ] **Step 4:** Aynı komut → PASS.
- [ ] **Step 5: Commit** `"Player: layout metrics and rail fitting (pure, tested)"`

### Görev 3: Yeni metinler

**Files:**
- Modify: `app/src/main/res/values/strings.xml`, `app/src/main/res/values-tr/strings.xml`
- Modify: `app/src/main/java/com/celtikarda/galerireels/ui/PlayerLayout.kt` (metin yardımcıları)
- Test: `app/src/test/java/com/celtikarda/galerireels/ui/PlayerStringsTest.kt`

**Interfaces:**
- Produces: `fun watchLine(isPhoto: Boolean, ordinal: Int): String`, `fun nextPillLabel(auto: Boolean): String`
- String adları (EN / TR):
  - `player_next` "Up next" / "Sıradaki"; `player_auto` "Auto" / "Otomatik"
  - `auto_next_on` "Auto-advance on" / "Otomatik geçiş açık"; `auto_next_off` "Auto-advance off" / "Otomatik geçiş kapalı"
  - `watch_first` "First time watching" / "İlk kez izliyorsun"; `watch_nth` "Watched %1$d times" / "%1$d. kez izliyorsun"
  - `view_first` "First time viewing" / "İlk kez bakıyorsun"; `view_nth` "Viewed %1$d times" / "%1$d. kez bakıyorsun"
  - `mute_action` "Mute" / "Sessize al"; `unmute_action` "Unmute" / "Sesi aç" (varsa mevcut adı kullan, yenisini ekleme)
  - `auto_next_pill_desc` "Auto-advance is %1$s, tap to change" / "Otomatik geçiş %1$s, değiştirmek için dokun" ve `on_word`/`off_word` "on"/"off" — "açık"/"kapalı" (varsa mevcut `on`/`off`)

- [ ] **Step 1: Failing tests** (`TestStrings.use("tr")` / `("en")`):
  - `turkishWatchLine`: `watchLine(false, 1)` == "İlk kez izliyorsun", `watchLine(false, 12)` == "12. kez izliyorsun", `watchLine(true, 3)` == "3. kez bakıyorsun"
  - `englishWatchLine`: `watchLine(false, 12)` == "Watched 12 times", `watchLine(true, 1)` == "First time viewing"
  - `pillLabels`: TR `nextPillLabel(true)` == "Otomatik", `(false)` == "Sıradaki"; EN "Auto" / "Up next"
  - `everyNewStringExistsInBothLanguages`: yukarıdaki her ad için iki dosyada da `str()` boş olmayan döner
- [ ] **Step 2:** Test → FAIL.
- [ ] **Step 3:** Metinleri ekle, iki yardımcıyı yaz (`ordinal <= 1` → `_first`).
- [ ] **Step 4:** Test → PASS.
- [ ] **Step 5: Commit** `"Player: strings for the watch line and the next pill"`

### Görev 4: `ReelActions` — sayfa eylemlerini tek sınıfta topla (yalnız taşıma)

**Files:**
- Create: `app/src/main/java/com/celtikarda/galerireels/ui/ReelActions.kt`
- Modify: `ui/ReelPage.kt` (lambda parametreleri → `actions: ReelActions`), `ui/ReelsScreen.kt` (ReelPage çağrısı, ~655–825)

**Interfaces:**
- Produces: `class ReelActions(...)` — bugün `ReelPage`'e giden bütün `on…` lambdaları aynı adlarla (`onToggleLike`, `onRemoveOneLike`, `onClearLikes`, `onShare`, `onToggleMute`, `onToggleBoost`, `onAddToList`, `onToggleFavorite`, `onInfo`, `onSeek`, `onSeekBy`, `onStepFrame`, `onPickSpeed`, `onPickSleep`, `onToggleAutoNext`, `onPip`, `onAbLoop`, `onTrim`, `onSaveFrame`, `onDelete: (() -> Unit)?`, `onDeleteMode: (() -> Unit)?`, `onViewsTap`, hareket lambdaları `onTogglePause`, `onSpeedHold`, `onRewindHold`, `onClearHold`, `onDoubleTapLike`, `onAdjust`, `onAdjustEnd`, `onZoomBy`, `onZoomEnd`). `ReelsScreen` içinde `fun actionsFor(item: VideoItem, active: Boolean): ReelActions`; gövdeler bugünkü lambdaların birebir aynısı.
- Consumes: yok.

- [ ] **Step 1:** Sınıfı ve `actionsFor` fonksiyonunu oluştur; `ReelPage` imzasında lambdalar yerine `actions`. `ActionRail`/`VideoProgress` çağrıları `actions.onX` ile.
- [ ] **Step 2:** Derle + testler: Global komut → BUILD SUCCESSFUL. `git diff --stat` yalnız bu üç dosya.
- [ ] **Step 3: Commit** `"Player: gather page callbacks into ReelActions (move only)"`

### Görev 5: ⋮ menüsünü ayrı dosyaya taşı (yalnız taşıma)

**Files:**
- Create: `app/src/main/java/com/celtikarda/galerireels/ui/ReelsMenu.kt`
- Modify: `ui/ReelsChrome.kt` (`ActionRail` içindeki üç `DropdownMenu`: ana menü 330–~503, hız 504–~527, uyku 528–~553)

**Interfaces:**
- Produces (hepsi `@Composable internal`):
  - `PlayerMenu(expanded: Boolean, onDismiss: () -> Unit, state: PlayerMenuState, actions: ReelActions, onOpenSpeed: () -> Unit, onOpenSleep: () -> Unit)`
  - `data class PlayerMenuState(val isPhoto: Boolean, val favorite: Boolean, val likes: Int, val muted: Boolean, val boost: Float, val speed: Float, val sleepAt: Long, val pipSupported: Boolean, val abLoop: Pair<Long, Long?>?, val autoNext: Boolean)`
  - `SpeedMenu(expanded: Boolean, onDismiss: () -> Unit, current: Float, onPick: (Float) -> Unit)`
  - `SleepMenu(expanded: Boolean, onDismiss: () -> Unit, onPick: (minutes: Int) -> Unit)`
- Consumes: `ReelActions` (Görev 4).

- [ ] **Step 1:** Menüleri satırı satırına aynı içerikle taşı; `ActionRail` bunları çağırsın.
- [ ] **Step 2:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `"Player: move the ⋮, speed and sleep menus to ReelsMenu.kt (move only)"`

### Görev 6: Ekran ölçüsü + yeni üst çubuk + ⋮ üst çubukta

**Files:**
- Modify: `ui/ReelsScreen.kt` (kök `Box` → `BoxWithConstraints`; `TopBar` çağrısı ~842), `ui/ReelsChrome.kt` (`TopBar`), `ui/ReelsMenu.kt` (yeni satırlar), `ui/ReelPage.kt` (`metrics` parametresi)

**Interfaces:**
- Consumes: `playerDensity`, `playerMetrics`, `railBudgetDp`, `fitRail`, `railActions`, `frameNumber` (Görev 2); `PlayerMenu` (Görev 5); `actionsFor` (Görev 4).
- Produces:
  - `TopBar(position: Int, total: Int, albumName: String, fullscreen: Boolean, metrics: PlayerMetrics, menu: @Composable (expanded: Boolean, onDismiss: () -> Unit) -> Unit, onBack: () -> Unit, onToggleFullscreen: () -> Unit, onHideUi: () -> Unit)`
  - `PlayerMenu` yeni parametreler: `sortOrder: SortOrder?` (null = sıralama satırı yok, silme modunda null), `onPickSort: (SortOrder) -> Unit`, `overflow: List<RailAction>`
  - `ReelActions` yeni alan: `onLock: () -> Unit` (`actionsFor` içinde bugünkü üst çubuk kilit akışı: `locked = true; clearView = false; lockHintTick++`)
  - `ReelPage(..., metrics: PlayerMetrics, railFit: RailFit, ...)`

- [ ] **Step 1:** `ReelsScreen` kökünde `BoxWithConstraints`; `val insets = WindowInsets.safeDrawing.asPaddingValues()`; `metrics = playerMetrics(playerDensity(maxHeight.value))`; `railFit = fitRail(railActions(current.isPhoto, deleting), railBudgetDp(maxHeight.value, top, bottom, metrics), metrics)` (`remember` anahtarları: yükseklik, insets, `current?.isPhoto`, `deleting`).
- [ ] **Step 2:** `TopBar`'ı yeniden yaz: sol geri (44 dp), ortada `frameNumber(position)` kehribar + " / " + `frameNumber(total)` krem (`MakaraType.Counter`, 22 sp) ve altında `albumName.upper()` (`MakaraType.Overline`, `Makara.CreamSoft`, `maxLines = 1`); sağda yatayda sade görünüm, tam ekran/çık, ⋮ (menü içeriği `menu` slotundan). Zemin: `Makara.Black` %80 → saydam dikey geçiş. Yükseklik `metrics.topBarDp` + üst inset. Kilit ve sıralama simgeleri üst çubuktan kalkar.
- [ ] **Step 3:** `PlayerMenu`: başa `overflow` düğmeleri (Hız → `onOpenSpeed`, Kilit → `actions.onLock`, Paylaş → `actions.onShare`); "Sırala ›" satırı (`sortOrder != null` ise) mevcut sıralama listesini ikinci bir `DropdownMenu`'de açar; "Sessize al/Sesi aç" satırı `actions.onToggleMute`. Menü `current` öğesi için `actionsFor(current, true)` ile kurulur.
- [ ] **Step 4:** `ActionRail`'deki ⋮ düğmesini kaldır (menü artık üstte).
- [ ] **Step 5:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `"Player: frame-counter top bar, ⋮ menu moves to the top"`

### Görev 7: Sağ sütun B3

**Files:**
- Modify: `ui/ReelsChrome.kt` (`ActionRail` → `PlayerRail`, `RailButton`), `ui/ReelPage.kt` (çağrı ~322)
- Create: `app/src/main/res/drawable/ic_share.xml` (24 dp çizgi simge: kutudan yukarı çıkan ok; yol `M12 3v12M7 8l5-5 5 5` + `M5 13v6a2 2 0 002 2h10a2 2 0 002-2v-6`, stroke 2, round cap/join)

**Interfaces:**
- Consumes: `RailFit`, `RailAction`, `PlayerMetrics` (Görev 2); `SpeedMenu` (Görev 5); `ReelActions`.
- Produces: `PlayerRail(shown: List<RailAction>, metrics: PlayerMetrics, liked: Boolean, likes: Int, speed: Float, actions: ReelActions, modifier: Modifier)`

- [ ] **Step 1:** `PlayerRail`: `shown` sırasıyla dikey, aralık `metrics.gapDp`. Kare düğme `metrics.buttonDp`, `MakaraShape.Control`, zemin `Makara.Black.copy(alpha = .55f)`.
  - LIKE: beğenildiyse zemin `Makara.Amber`, simge `ic_heart_filled` `Makara.OnAmber`; değilse `ic_heart_outline` `Makara.Cream`. Altında `likes > 0 && metrics.showLikeCount` ise `"×" + formatCount(likes)` (`MakaraType.CounterSmall`, `Makara.CreamSoft`). Basılı tutma → mevcut beğeni geri alma menüsü; zıplama animasyonu korunur.
  - SHARE: `ic_share`, `actions.onShare`.
  - SPEED: metin `formatSpeed(speed)` Big Shoulders 20 sp; `speed != 1f` ise `Makara.Amber`; dokununca `SpeedMenu`.
  - LOCK: `ic_lock`, `actions.onLock`. Dikeyde de çalışır.
  - DELETE: zemin `Makara.Error`, simge `ic_delete` `Makara.OnError`, `actions.onDelete`.
  - Göz/izlenme ve ses düğmeleri kaldırılır.
- [ ] **Step 2:** `ReelPage` sağdaki %35 siyah yatay geçişi kaldırır (düğmelerin kendi zemini var).
- [ ] **Step 3:** `formatSpeed` "x" yerine "×" (U+00D7) döndürsün.
- [ ] **Step 4:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `"Player: B3 right rail (like ×N, share, speed, lock)"`

### Görev 8: Alt bilgi

**Files:**
- Modify: `ui/ReelsChrome.kt` (`BottomInfo`, `Avatar` silinir), `ui/ReelPage.kt` (çağrı ~297), `ui/ReelsScreen.kt` (`viewCountedId`)

**Interfaces:**
- Consumes: `watchOrdinal` (Görev 2), `watchLine` (Görev 3), `PlayerMetrics`.
- Produces: `BottomInfo(item: VideoItem, favorite: Boolean, ordinal: Int, muted: Boolean, boost: Float, abLoop: Pair<Long, Long?>?, sleepAt: Long, metrics: PlayerMetrics, pill: (@Composable () -> Unit)?, modifier: Modifier)`

- [ ] **Step 1:** `ReelsScreen`: `var viewCountedId by remember { mutableStateOf<Long?>(null) }`; `ReelsPlayback`'in `onViewed` geri çağrısında mevcut işe ek olarak `viewCountedId = it.id`; sayfa değişince `null`. `ReelPage`'e `ordinal = watchOrdinal(views, viewCountedId == item.id)`.
- [ ] **Step 2:** `BottomInfo`:
  - 1. satır "tarih · saat": `formatDate(item.dateMillis) + " · " + HH:mm` (Inter SemiBold 17 sp, `Makara.Cream`).
  - 2. satır (`metrics.showDetailLines`): favoriyse 13 dp ★ (`ic_star`, `Makara.CreamSoft`) + `str(R.string.favorite) + " · "`, sonra `watchLine(item.isPhoto, ordinal)`; fotoğrafta sonuna " · W × H · boyut".
  - 3. satır (`metrics.showDetailLines` ve en az biri açıksa): Sessiz (`ic_volume_off`) · %200 (`str(R.string.percent, 200)`) · Uyku kalan (son dakikada saniyeli ve `Makara.Amber`) · A-B aralığı (`ic_repeat`). Simgeler 14 dp `Makara.CreamSoft`; emoji yok.
  - `pill` verilmişse (sıkışık) en altta.
  - Hepsi `maxLines = 1`, `TextOverflow.Ellipsis`. Genişlik en fazla 420 dp; sağ dolgu `metrics.buttonDp + 24.dp`. Zemin: saydam → `Makara.Black` %93 dikey geçiş.
- [ ] **Step 3:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** `"Player: bottom info with date, watch count and state line"`

### Görev 9: Sıradaki/Otomatik hapı

**Files:**
- Modify: `ui/ReelsChrome.kt` (yeni `NextPill`), `ui/ReelPage.kt`, `ui/ReelsScreen.kt` (`next` öğesi, aç/kapa + baloncuk), `ui/ReelsMenu.kt` ("Bitince" satırı kalkar)
- Modify: `ui/PlayerLayout.kt` + `PlayerLayoutTest.kt`

**Interfaces:**
- Consumes: `nextPillLabel` (Görev 3), `frameNumber`.
- Produces: `fun pillShown(hasNext: Boolean, deleting: Boolean): Boolean = hasNext && !deleting`; `NextPill(auto: Boolean, nextNumber: Int, next: VideoItem, onToggle: () -> Unit, modifier: Modifier)`

- [ ] **Step 1: Failing test** `pillHiddenOnLastAndInDeleteMode`: `pillShown(false, false)` false, `pillShown(true, true)` false, `pillShown(true, false)` true. Çalıştır → FAIL; yaz → PASS.
- [ ] **Step 2:** `NextPill`: 44 dp dokunma alanı, içinde ≥30 dp yüksek hap, `RoundedCornerShape(50)`, zemin `Makara.Black.copy(alpha = .6f)`. Metin: `nextPillLabel(auto)` (açıkken `Makara.Cream` SemiBold, kapalıyken `Makara.CreamSoft`) · ok "↑" (açıkken `Makara.Amber`) · `frameNumber(nextNumber)` Big Shoulders 14 sp `Makara.Amber` · sıradaki video ise `" · " + formatDuration(next.durationMs)`. Kenar 1 dp: açık `Makara.Amber` %55, kapalı `Makara.Cream` %18. `semantics { role = Role.Switch; stateDescription }` + `contentDescription = str(R.string.auto_next_pill_desc, …)`.
- [ ] **Step 3:** `ReelPage`: `next = items.getOrNull(index + 1)`; `pillShown(...)` ise NORMAL'de ilerleme şeridinin altında ortada (alt dolgu 8 dp + gezinme inset'i), SIKIŞIK/ÇOK SIKIŞIK'ta `BottomInfo(pill = …)`. Aç/kapa: `vm.stats.updateAutoAdvance(!vm.stats.autoAdvance)` + baloncuk `auto_next_on/off`.
- [ ] **Step 4:** `PlayerMenu`'den "Bitince: …" satırını ve `autoNext` alanını kaldır (Ayarlar'daki kalır).
- [ ] **Step 5:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 6: Commit** `"Player: next/auto pill toggles auto-advance"`

### Görev 10: İlerleme şeridi + sarma önizlemesi

**Files:**
- Create: `app/src/main/java/com/celtikarda/galerireels/ui/ReelsProgress.kt` (`VideoProgress` buraya taşınır ve yeniden çizilir)
- Modify: `ui/ReelsChrome.kt` (eski `VideoProgress` silinir), `ui/ReelPage.kt` (çağrı ~363)

**Interfaces:**
- Produces: `VideoProgress(progress: () -> Float, durationMs: Long, uri: Uri, maxPreviewDp: Float, onSeek: (Float) -> Unit, modifier: Modifier)` — `maxPreviewDp = min(140f, maxHeight * 0.30f)` ekran düzeyinden gelir.

- [ ] **Step 1:** Dinlenirken: üstte geçen/toplam süre (12 sp `Makara.CreamSoft`, sol/sağ), altında 12 parçalı şerit (parça arası 2 dp, `MakaraShape.Frame`, izlenen `Makara.Amber`, kalan `Makara.Cream` %28) + 3 dp × 18 dp `Makara.Amber` oynatma çizgisi. Parça doluluğu `progress` ile: tam dolu parçalar + kısmi parça. 100 ms okuma döngüsü korunur.
- [ ] **Step 2:** Sararken: şerit yüksekliği `animateDpAsState(if (dragging) 24.dp else 10.dp)`; üstünde tek kare (`SeekPreview`, mevcut akış aynı) `maxPreviewDp` yükseklikte, `Makara.Surface` zemin + `MakaraShape.Frame`; altında `"02:14 / 05:40"` `MakaraType.Counter` `Makara.Cream`. Dokunma alanı dinlenirken en az 32 dp.
- [ ] **Step 3:** Yatayda iki yanda 24 dp, dikeyde 16 dp kenar boşluğu.
- [ ] **Step 4:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `"Player: segmented progress strip and single-frame scrub preview"`

### Görev 11: Sistem alanları ve sıkışık düzen

**Files:**
- Modify: `ui/ReelPage.kt`, `ui/ReelsScreen.kt`, `ui/ReelsChrome.kt`

- [ ] **Step 1:** Kabuktaki `statusBarsPadding`/`navigationBarsPadding` → `windowInsetsPadding(WindowInsets.safeDrawing.only(...))` (üst çubuk: Top + Horizontal; sütun: Bottom + End; alt bilgi/şerit/hap: Bottom + Horizontal). Yatayda çentik hangi yandaysa içerik ondan kaçar.
- [ ] **Step 2:** Sütunun alt kenarı `metrics.bottomAreaDp` + alt inset; NORMAL'de alt bilgi `bottom = 112 dp`, şerit `64 dp`, hap `8 dp` (alt inset üstüne).
- [ ] **Step 3:** `DeleteModeHeader`/`CleanupBar` üst dolguları `metrics.topBarDp + 4` ve `+ 94` (bugünkü 60/150 yerine) + üst inset.
- [ ] **Step 4:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `"Player: safe-area insets and compact layout"`

### Görev 12: Göstergelerin renkleri

**Files:**
- Modify: `ui/ReelsIndicators.kt`, `ui/ReelsDeleteMode.kt`, `ui/ReelsChrome.kt` (`PlayIcon`, `ErrorBox`)

- [ ] **Step 1:** `Color.White` → `Makara.Cream`, yarı saydam siyah zeminler → `Makara.Black.copy(alpha = …)` (aynı alfa), eski adlar → `Makara.*`. Şekil/animasyon değişmez.
- [ ] **Step 2:** Global komut → BUILD SUCCESSFUL.
- [ ] **Step 3: Commit** `"Player: indicators and overlays in Makara colours"`

### Görev 13: Eski renk adlarını sil

**Files:**
- Modify: `ui/Colors.kt` (29–36 arası eski adlar silinir), `ui/AlbumsScreen.kt`, `ui/RecapScreen.kt` (+ `ic_send` → `ic_share`), `ui/SettingsScreen.kt`, `ui/GaleriReelsApp.kt`, `ui/ReelsScreen.kt` (beğenileri temizle onayı ~1053 → `Makara.Error`)
- Test: `app/src/test/java/com/celtikarda/galerireels/ui/MakaraColorsTest.kt`

- [ ] **Step 1: Failing test** `pillTextIsReadable`: `contrast(Makara.CreamSoft, Makara.Black) >= 4.5` ve `contrast(Makara.OnError, Makara.Error) >= 4.5`. (Geçerse de kalır: renk değişikliğine karşı kilit.)
- [ ] **Step 2:** Her kullanım `Makara.*` (`LikeRed`/`InstaBlue`/`FavoriteYellow`/`CleanupGreen` → `Makara.Amber`, `DeleteRed` → `Makara.Error`, `StoryRing` → kullanım silinir). Eski adlar silinir.
- [ ] **Step 3:** `grep -rn "LikeRed\|InstaBlue\|FavoriteYellow\|CleanupGreen\|DeleteRed\|StoryRing" app/src` → boş. Global komut → BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** `"Colours: drop the legacy Instagram-era names"`

### Görev 14: Temizlik, görsel kontrol, akıcılık

**Files:**
- Delete (kullanılmıyorsa): `res/drawable/ic_send.xml`, `ic_eye.xml`; kullanılmayan metinler (`original_audio`, `view_count`, `sound`, `when_ends_menu` vb. — Android Lint `UnusedResources` ile bul)
- Ledger: `.superpowers/sdd/2026-12-13-oynatici-makara/progress.md` (ölçümler, ekran görüntüleri listesi)

- [ ] **Step 1:** `./gradlew lintDebug` → `UnusedResources` listesindeki oynatıcıdan kalanları sil. Global komut → BUILD SUCCESSFUL. **Commit** `"Cleanup: unused player strings and icons"`
- [ ] **Step 2: Emülatör** (GR_API36). x86_64 için geçici `abiFilters += "x86_64"` ile release, sonra `git checkout app/build.gradle.kts`. Test videoları `/sdcard/DCIM/Camera`'ya. Her durumda bir video + bir fotoğraf, dikey + tam ekran, ⋮ açık, sararken; ekran görüntüsü:
  - Pixel 6 varsayılan; `wm size 720x1280 && wm density 320` (360×640 dp); `wm size 1080x1000 && wm density 420` (yarım yükseklik, SIKIŞIK); `wm size 1600x2560 && wm density 320` (tablet); `settings put system font_scale 1.3`; 3 tuşlu gezinme (`cmd overlay enable com.android.internal.systemui.navbar.threebutton`); İngilizce dil. Sonunda hepsini sıfırla.
  - Beklenen: Review Focus 1–5'teki hiçbir hata yok; çakışma, kesilme, sistem alanı altında kalma yok.
- [ ] **Step 3: Telefon** (vivo V2441; her `input` öncesi arama durumu + ön plandaki uygulama kontrolü; ses ayarına dokunma). Veriyi yedekle (iç + `/sdcard/Documents/GaleriReels`), release kur, `cmd package compile -m speed-profile -f`, aynı klasörde 30 kaydırma × 3 tur `dumpsys gfxinfo` jank % ve 99. yüzdelik; aynısını `main` release ile. Beklenen: jank `main`'den yüksek değil. Veriyi geri yükle (md5 karşılaştır).
- [ ] **Step 4:** Arda'nın el testi listesi: kaydır, çift dokun, kenar basılı tutma, sarma, kilit dikey/yatay, hap aç/kapa, ⋮ (sırala, sessiz, favori), silme modu, PiP, fotoğraf.
- [ ] **Step 5:** Arda onaylarsa `main`'e fast-forward + push (PR yok).
