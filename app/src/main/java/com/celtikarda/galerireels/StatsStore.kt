package com.celtikarda.galerireels

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Bir videonun kayıtlı bilgileri */
data class VideoStat(
    /** En az bir kez beğenildi (Beğendiklerin klasörü, temizlikte koruma) */
    val liked: Boolean = false,
    /** Kaç kez beğenildi; kalp her açılışta yeniden basılabilir, her basış bir beğeni ekler */
    val likes: Int = 0,
    /** Beğeninin en son değiştiği an; iki kayıt birleşirken yenisi geçerli olur */
    val likeChangedAt: Long = 0,
    val views: Int = 0,
    val lastViewedAt: Long = 0,
)

/** Uygulamanın Android çöp kutusuna taşıdığı video veya fotoğraf (30 gün sonra Android kendisi siler) */
data class TrashedVideo(val id: Long, val key: String, val name: String, val bytes: Long, val at: Long, val isPhoto: Boolean = false)

/** Kullanıcının kendi listesi (VLC'deki oynatma listeleri gibi); videolar [VideoItem.key] ile tutulur, eklenme sırasıyla */
data class Playlist(val id: String, val name: String, val keys: List<String>)

/** Dosyadan okunan ya da dosyaya yazılacak her şey */
internal class SavedData(
    val videos: Map<String, VideoStat>,
    /** gün ("2026-10-20") → video anahtarı → o gün kaç kez izlendi */
    val days: Map<String, Map<String, Int>>,
    /** Uygulamanın açıldığı günler */
    val activeDays: Set<String>,
    /** gün → o gün temizlenen (çöp kutusuna taşınan) bayt */
    val cleaned: Map<String, Long>,
    val trash: List<TrashedVideo>,
    /** başarım → açıldığı an */
    val achievements: Map<String, Long>,
    /** Ana ekrandan, Tüm videolar'dan ve önerilerden gizlenen klasör kimlikleri */
    val hiddenAlbums: Set<String> = emptySet(),
    /** Kullanıcının seçtiği medya modu (yedekten geri yüklenince tekrar sormasın) */
    val mediaMode: MediaMode? = null,
    /** Kullanıcının seçtiği görünüm teması */
    val themeMode: ThemeMode? = null,
    /** Sol kenara basılı tutma işlemi */
    val leftHoldAction: EdgeHoldAction? = null,
    /** Sağ kenara basılı tutma işlemi */
    val rightHoldAction: EdgeHoldAction? = null,
    /** Reels sırası karışık mı (false: yeniden eskiye) */
    val shuffled: Boolean? = null,
    /** Kullanıcının seçtiği sıra; hiç seçmediyse null */
    val sortOrder: SortOrder? = null,
    /** Ayarlar: arka planda oynatma, otomatik geçiş, ses dengeleme */
    val backgroundPlay: Boolean? = null,
    val autoAdvance: Boolean? = null,
    val normalizeAudio: Boolean? = null,
    /** Ses max iken ses açma tuşu %200'e kadar yükseltsin mi */
    val volumeKeyBoost: Boolean? = null,
    /** Ses tuşlarında uygulamanın çubuğu mu, telefonun kendi çubuğu mu */
    val ownVolumeBar: Boolean? = null,
    /** Kendi listelerin, ekrandaki sırayla */
    val playlists: List<Playlist> = emptyList(),
    /** Listeler en son ne zaman değişti; iki kayıt birleşirken yenisi geçerli olur (silinen liste geri gelmesin) */
    val playlistsChangedAt: Long = 0,
)

/**
 * Hareket ipuçları yalnız uygulamayı ilk kez açana gösterilir. Kayıt yoksa ([stored] null) içerik
 * türünü seçmiş olan eski kullanıcıdır, güncellemeden sonra görmez.
 */
internal fun initialTutorialSeen(stored: Boolean?, mediaModeAsked: Boolean): Boolean = stored ?: mediaModeAsked

/**
 * Beğeniler, izlenme sayıları ve günlük izleme geçmişi. Aynı JSON dosyası iki yerde tutulur:
 * uygulamanın kendi klasöründe (hızlı açılış için) ve kullanıcının seçtiği klasörde (uygulama
 * silinse de kalsın diye). Videolar dosya adı + boyutuyla tanınır ([VideoItem.key]).
 * Günlük geçmiş aylık özet ve başarımlar ("7 gün üst üste") için tutulur.
 */
class StatsStore(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext
    private val localFile = AtomicFile(File(appContext.filesDir, DataFolder.DATA_FILE))
    private val prefs = appContext.getSharedPreferences("data_folder", Context.MODE_PRIVATE)

    /** video anahtarı → bilgiler */
    private val stats = mutableStateMapOf<String, VideoStat>()
    /**
     * gün → video anahtarı → o gün kaç kez izlendi. Yalnızca ana iş parçacığında değişir; ana ekranın
     * verisi arka planda hesaplanırken de okunduğu için değiştiren ve arkada okuyan yerler
     * [historyLock] ile korunur.
     */
    private val days = HashMap<String, HashMap<String, Int>>()
    private val activeDays = sortedSetOf<String>()
    private val historyLock = Any()
    /** gün → o gün temizlenen bayt */
    private val cleaned = mutableStateMapOf<String, Long>()

    /** Günlük geçmiş ya da aktif günler değişince ekranların (aylık özet, başarımlar) yenilenmesi için */
    var historyRevision by mutableIntStateOf(0)
        private set

    /** Çöp kutusuna taşıdıklarımız; geri getirilebilir ya da kalıcı silinebilir */
    val trashed = mutableStateListOf<TrashedVideo>()
    val cleanedToday: Long get() = cleaned[today()] ?: 0L
    val cleanedTotal: Long get() = cleaned.values.sum()

    /** Açılmış başarımlar → açıldığı an */
    val unlocked = mutableStateMapOf<String, Long>()

    /** Gizlenen klasör kimlikleri (Tüm videolar, Tarihte bugün ve Temizlik'ten hariç tutulur) */
    val hiddenAlbums = mutableStateListOf<String>()

    fun hideAlbum(albumId: String) {
        if (albumId !in hiddenAlbums) {
            hiddenAlbums += albumId
            historyRevision++
            scheduleSave()
        }
    }

    fun unhideAlbum(albumId: String) {
        if (hiddenAlbums.remove(albumId)) {
            historyRevision++
            scheduleSave()
        }
    }

    fun unhideAllAlbums() {
        if (hiddenAlbums.isNotEmpty()) {
            hiddenAlbums.clear()
            historyRevision++
            scheduleSave()
        }
    }

    /** Kendi listelerin */
    val playlists = mutableStateListOf<Playlist>()
    private var playlistsChangedAt = 0L

    private fun playlistsChanged() {
        playlistsChangedAt = System.currentTimeMillis()
        scheduleSave()
    }

    /** Yeni liste açar, kimliğini döner; ad boşsa açmaz */
    fun createPlaylist(name: String): String? {
        val clean = name.trim().take(MAX_PLAYLIST_NAME)
        if (clean.isEmpty()) return null
        val id = "l" + System.currentTimeMillis().toString(36) + (0..999).random().toString(36)
        playlists += Playlist(id, clean, emptyList())
        playlistsChanged()
        return id
    }

    fun renamePlaylist(id: String, name: String) {
        val clean = name.trim().take(MAX_PLAYLIST_NAME)
        val i = playlists.indexOfFirst { it.id == id }
        if (i < 0 || clean.isEmpty() || playlists[i].name == clean) return
        playlists[i] = playlists[i].copy(name = clean)
        playlistsChanged()
    }

    fun deletePlaylist(id: String) {
        if (playlists.removeAll { it.id == id }) playlistsChanged()
    }

    /** Video listede yoksa sona ekler, varsa çıkarır; sonunda listede mi */
    fun togglePlaylistItem(id: String, key: String): Boolean {
        val i = playlists.indexOfFirst { it.id == id }
        if (i < 0) return false
        val list = playlists[i]
        val inside = key in list.keys
        playlists[i] = list.copy(keys = if (inside) list.keys - key else list.keys + key)
        playlistsChanged()
        return !inside
    }

    /** En son izlenen videoların anahtarları, yeniden eskiye */
    fun recentKeys(limit: Int): List<String> =
        stats.entries.filter { it.value.views > 0 }.sortedByDescending { it.value.lastViewedAt }.take(limit).map { it.key }

    /** En az bir kez izlenmiş videoların anahtarları */
    fun watchedKeys(): Set<String> = stats.filterValues { it.views > 0 }.keys

    val maxViewsOfOne: Int get() = stats.values.maxOfOrNull { it.views } ?: 0

    /** Uygulamanın üst üste açıldığı en uzun gün sayısı */
    fun bestStreak(): Int {
        historyRevision // Compose gözlemi için
        return computeBestStreak(activeDays)
    }

    /** Bugün (ya da dün) itibarıyla devam eden üst üste açılma serisi */
    fun currentStreak(todayDate: LocalDate = LocalDate.now()): Int {
        historyRevision
        return computeCurrentStreak(activeDays, todayDate)
    }

    // --- Aylık özet sorguları

    /** Kayıtta verisi olan aylar (en yeniden eskiye); içinde bulunduğumuz ay her zaman listededir */
    fun availableMonths(): List<YearMonth> {
        historyRevision
        val months = HashSet<YearMonth>()
        months += YearMonth.now()
        (days.keys + activeDays + cleaned.keys).forEach { day ->
            if (day.length >= 7) runCatching { YearMonth.parse(day.substring(0, 7)) }.getOrNull()?.let { months += it }
        }
        return months.sortedDescending()
    }

    /** Verilen ayda hangi video kaç kez izlendi (video anahtarı → izlenme sayısı) */
    fun monthViews(month: YearMonth): Map<String, Int> {
        historyRevision
        val prefix = month.toString() // "2026-10"
        val totals = HashMap<String, Int>()
        synchronized(historyLock) {
            for ((date, dayCounts) in days) {
                if (!date.startsWith(prefix)) continue
                for ((key, count) in dayCounts) {
                    if (count > 0) totals[key] = (totals[key] ?: 0) + count
                }
            }
        }
        return totals
    }

    /** Verilen ayda uygulamanın kullanıldığı gün sayısı */
    fun monthActiveDays(month: YearMonth): Int {
        historyRevision
        val prefix = month.toString()
        val seen = HashSet<String>()
        synchronized(historyLock) {
            activeDays.filterTo(seen) { it.startsWith(prefix) }
            days.keys.filterTo(seen) { it.startsWith(prefix) }
        }
        cleaned.entries.filter { it.key.startsWith(prefix) && it.value > 0 }.mapTo(seen) { it.key }
        return seen.size
    }

    /** Verilen ayda temizlenen toplam bayt */
    fun monthCleanedBytes(month: YearMonth): Long {
        historyRevision
        val prefix = month.toString()
        return cleaned.entries.filter { it.key.startsWith(prefix) }.sumOf { it.value }
    }

    // --- Yıl özeti sorguları

    /** Verilen yılın günlük izlemeleri (gün → video anahtarı → sayı) */
    fun yearDayViews(year: Int): Map<String, Map<String, Int>> {
        historyRevision
        val prefix = "$year-"
        return synchronized(historyLock) { days.filterKeys { it.startsWith(prefix) }.mapValues { HashMap(it.value) } }
    }

    /** Verilen yılda gün gün temizlenen bayt */
    fun yearCleaned(year: Int): Map<String, Long> {
        historyRevision
        val prefix = "$year-"
        return cleaned.filterKeys { it.startsWith(prefix) }
    }

    /** Verilen yılda uygulamanın açıldığı günler */
    fun yearActiveDays(year: Int): Set<String> {
        historyRevision
        val prefix = "$year-"
        return synchronized(historyLock) { activeDays.filterTo(HashSet()) { it.startsWith(prefix) } }
    }

    /** Verilen yılda beğenilen video sayısı */
    fun yearLikedCount(year: Int): Int =
        stats.values.count { s ->
            s.liked && s.likeChangedAt > 0 &&
                Instant.ofEpochMilli(s.likeChangedAt).atZone(ZoneId.systemDefault()).year == year
        }

    /** Verilen ayda beğenilen video sayısı */
    fun monthLikedCount(month: YearMonth): Int =
        stats.values.count { s ->
            s.liked && s.likeChangedAt > 0 &&
                YearMonth.from(Instant.ofEpochMilli(s.likeChangedAt).atZone(ZoneId.systemDefault())) == month
        }

    fun recordUnlocked(ids: List<String>) {
        val now = System.currentTimeMillis()
        ids.forEach { if (it !in unlocked) unlocked[it] = now }
        scheduleSave()
    }

    var loaded by mutableStateOf(false)
        private set
    /** Seçilen klasör; seçilmediyse ya da izni kalmadıysa null */
    var folder by mutableStateOf<DataFolder?>(null)
        private set
    /** Kullanıcı klasör seçmeyi "Şimdi değil" diye geçti; ayarlardan seçebilir */
    var folderPromptDismissed by mutableStateOf(prefs.getBoolean(KEY_DISMISSED, false))
        private set
    /** Uygulamadan çıkınca ya da ekran kapanınca videonun sesi arka planda devam etsin mi */
    var backgroundPlay by mutableStateOf(prefs.getBoolean(KEY_BG_PLAY, false))
        private set
    /** Geçmiş yıllarda tam bugün çekilmiş video varsa 19:00'da bildirim (MemoryAlarm) */
    var memoriesNotify by mutableStateOf(prefs.getBoolean(KEY_MEMORIES_NOTIFY, true))
        private set
    /** Ana ekrandaki "haber verelim mi?" şeridi bir kez gösterilir */
    var notifyAsked by mutableStateOf(prefs.getBoolean(KEY_NOTIFY_ASKED, false))
        private set
    /** Aralık-Ocak'ta ana ekranda kar, yılbaşında konfeti */
    var seasonalEffects by mutableStateOf(prefs.getBoolean(KEY_SEASONAL, true))
        private set
    /** Video bitince başa sarmak yerine sıradaki videoya geçilsin mi */
    var autoAdvance by mutableStateOf(prefs.getBoolean(KEY_AUTO_ADVANCE, false))
        private set
    /** Ses dengeleme: kısık sesleri yükseltip patlayan sesleri bastırır (videolar arası seviye eşitlenir) */
    var normalizeAudio by mutableStateOf(prefs.getBoolean(KEY_NORMALIZE, false))
        private set
    /** Telefonun sesi max iken ses açma tuşu videoyu %20'şer %200'e kadar yükseltir */
    var volumeKeyBoost by mutableStateOf(prefs.getBoolean(KEY_VOLUME_KEY_BOOST, true))
        private set
    /** Reels'te ses tuşları uygulamanın su gibi akan çubuğunu gösterir; kapalıysa telefonun kendi ses çubuğu (tuşla %200 yükseltme de kapanır) */
    var ownVolumeBar by mutableStateOf(prefs.getBoolean(KEY_OWN_VOLUME_BAR, true))
        private set
    /** Reels sırası: karışık ya da yeniden eskiye (uygulama kapanınca da hatırlanır) */
    var shuffled by mutableStateOf(prefs.getBoolean(KEY_SHUFFLED, true))
        private set
    /** Reels sırası ([startSortOrder]) */
    var sortOrder by mutableStateOf(startSortOrder(prefs.getString(KEY_SORT_ORDER, null), shuffled))
        private set
    /** Gösterilecek içerik türü: Videolar, Fotoğraflar ya da Tümü */
    var mediaMode by mutableStateOf(
        MediaMode.entries.firstOrNull { it.name == prefs.getString(KEY_MEDIA_MODE, null) } ?: MediaMode.VIDEOS,
    )
        private set
    /** İçerik türünü kullanıcı kendi seçti (ilk açılışta kendiliğinden seçilen yedeğe yazılmaz) */
    var mediaModeAsked by mutableStateOf(prefs.getBoolean(KEY_MEDIA_MODE_ASKED, false))
        private set
    /** İlk videolardaki hareket ipuçları bitti mi */
    var tutorialSeen by mutableStateOf(
        initialTutorialSeen(if (prefs.contains(KEY_TUTORIAL_SEEN)) prefs.getBoolean(KEY_TUTORIAL_SEEN, false) else null, mediaModeAsked),
    )
        private set
    /** Görülen ipuçları */
    var hintsSeen by mutableStateOf(
        prefs.getStringSet(KEY_HINTS_SEEN, null).orEmpty().let { names -> PlayerHint.entries.filterTo(HashSet()) { it.name in names } }.toSet(),
    )
        private set
    /** Uygulama hiç kullanılmadı: içerik türü ne seçildi ne de kendiliğinden belirlendi */
    val neverStarted: Boolean get() = !mediaModeAsked && !prefs.contains(KEY_MEDIA_MODE)
    /** Uygulama arayüzünün renk teması: Gece, Aydınlık ya da Sistem */
    var themeMode by mutableStateOf(
        ThemeMode.entries.firstOrNull { it.name == prefs.getString(KEY_THEME_MODE, null) } ?: ThemeMode.DARK,
    )
        private set
    /** Reels ekranında sol kenara (%25) basılı tutulunca yapılacak işlem */
    var leftHoldAction by mutableStateOf(
        EdgeHoldAction.entries.firstOrNull { it.name == prefs.getString(KEY_LEFT_HOLD, null) } ?: EdgeHoldAction.REWIND,
    )
        private set
    /** Reels ekranında sağ kenara (%25) basılı tutulunca yapılacak işlem */
    var rightHoldAction by mutableStateOf(
        EdgeHoldAction.entries.firstOrNull { it.name == prefs.getString(KEY_RIGHT_HOLD, null) } ?: EdgeHoldAction.FAST_FORWARD,
    )
        private set
    /** Klasöre en son başarıyla yazılan an */
    var lastFolderSave by mutableStateOf(prefs.getLong(KEY_LAST_SAVE, 0L))
        private set
    /** Klasöre yazılamadıysa kullanıcıya gösterilecek açıklama */
    var folderError by mutableStateOf<String?>(null)
        private set

    private var saveJob: Job? = null
    private var readmeChecked = false

    fun stat(key: String): VideoStat = stats[key] ?: VideoStat()

    val totalLikes: Int get() = stats.values.count { it.liked }
    val totalViews: Int get() = stats.values.sumOf { it.views }
    val watchedVideos: Int get() = stats.values.count { it.views > 0 }

    fun load() {
        scope.launch {
            val (saved, savedFolder) = withContext(Dispatchers.IO) {
                val folder = restoreFolder()
                // Uygulamanın kendi kopyası yoksa (veriler silindiyse) klasördekinden aç
                val saved = readLocal() ?: folder?.let { f -> runCatching { f.readData(appContext)?.let(::parse) }.getOrNull() }
                saved to folder
            }
            saved?.let { absorb(it) }
            // Android çöp kutusundakileri 30 gün sonra siliyor
            val expired = System.currentTimeMillis() - 30L * 24 * 60 * 60 * 1000
            trashed.removeAll { it.at < expired }
            folder = savedFolder
            loaded = true
            markActiveToday()
        }
    }

    suspend fun awaitLoaded() {
        snapshotFlow { loaded }.first { it }
    }

    fun addLike(key: String) = changeLikes(key, +1)

    fun removeLike(key: String) = changeLikes(key, -1)

    fun clearLikes(key: String) = changeLikes(key, -stat(key).likes)

    private fun changeLikes(key: String, delta: Int) {
        val likes = (stat(key).likes + delta).coerceAtLeast(0)
        stats[key] = stat(key).copy(liked = likes > 0, likes = likes, likeChangedAt = System.currentTimeMillis())
        scheduleSave()
    }

    fun addView(key: String) {
        val current = stat(key)
        stats[key] = current.copy(views = current.views + 1, lastViewedAt = System.currentTimeMillis())
        synchronized(historyLock) {
            val day = days.getOrPut(today()) { HashMap() }
            day[key] = (day[key] ?: 0) + 1
            activeDays.add(today())
        }
        historyRevision++
        scheduleSave()
    }

    /** Temizlikte çöp kutusuna taşındılar; bugün temizlenene eklenir */
    fun recordTrashed(videos: List<VideoItem>) {
        val now = System.currentTimeMillis()
        videos.forEach { trashed += TrashedVideo(it.id, it.key, it.name, it.sizeBytes, now, it.isPhoto) }
        cleaned[today()] = cleanedToday + videos.sumOf { it.sizeBytes }
        synchronized(historyLock) { activeDays.add(today()) }
        historyRevision++
        scheduleSave()
    }

    /** Çöp kutusundan geri getirildiler: temizlenmiş sayılmazlar */
    fun recordRestored(ids: Set<Long>) {
        val restored = trashed.filter { it.id in ids }
        trashed.removeAll(restored)
        restored.forEach { t ->
            val day = dayOf(t.at)
            cleaned[day] = ((cleaned[day] ?: 0L) - t.bytes).coerceAtLeast(0L)
        }
        historyRevision++
        scheduleSave()
    }

    /** Kalıcı silindiler (ya da 30 gün doldu): temizlenmiş sayılmaya devam ederler */
    fun recordDeleted(ids: Set<Long>) {
        if (trashed.removeAll { it.id in ids }) scheduleSave()
    }

    /** Uygulamaya girilen gün sayısı */
    val activeDayCount: Int
        get() {
            historyRevision
            return synchronized(historyLock) { activeDays.size }
        }

    /** Uygulamanın bugün açıldığını kaydeder (başarımlarda "üst üste gün" için) */
    fun markActiveToday() {
        if (synchronized(historyLock) { activeDays.add(today()) }) {
            historyRevision++
            scheduleSave()
        }
    }

    /**
     * Klasör seçme penceresinden dönen klasörü kullanmaya başlar. İçinde önceden kalmış veri varsa
     * (ör. uygulama silinip yeniden kurulduysa) şimdikilerle birleştirir; geri gelen video sayısını döner.
     */
    suspend fun useFolder(treeUri: Uri): Result<Int> = runCatching {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        appContext.contentResolver.takePersistableUriPermission(treeUri, flags)
        val (newFolder, existing) = withContext(Dispatchers.IO) {
            val opened = DataFolder.open(appContext, treeUri)
            opened to opened.readData(appContext)?.let { runCatching { parse(it) }.getOrNull() }
        }
        existing?.let {
            absorb(it)
            // Uygulamayı daha önce kullanmış: hareket ipuçları gerekmez
            markTutorialSeen()
        }

        val old = folder
        if (old != null && old.treeUri != treeUri) {
            runCatching { appContext.contentResolver.releasePersistableUriPermission(old.treeUri, flags) }
        }
        folder = newFolder
        readmeChecked = false
        prefs.edit {
            putString(KEY_TREE, treeUri.toString())
            putString(KEY_DIR, newFolder.dirId)
        }
        save()
        folderError?.let { error(it) }
        existing?.videos?.size ?: 0
    }

    fun dismissFolderPrompt() {
        folderPromptDismissed = true
        prefs.edit { putBoolean(KEY_DISMISSED, true) }
    }

    fun updateMemoriesNotify(enabled: Boolean) {
        memoriesNotify = enabled
        prefs.edit { putBoolean(KEY_MEMORIES_NOTIFY, enabled) }
    }

    fun markNotifyAsked() {
        notifyAsked = true
        prefs.edit { putBoolean(KEY_NOTIFY_ASKED, true) }
    }

    fun updateSeasonalEffects(enabled: Boolean) {
        seasonalEffects = enabled
        prefs.edit { putBoolean(KEY_SEASONAL, enabled) }
    }

    fun updateBackgroundPlay(enabled: Boolean) {
        backgroundPlay = enabled
        prefs.edit { putBoolean(KEY_BG_PLAY, enabled) }
        scheduleSave()
    }

    fun updateAutoAdvance(enabled: Boolean) {
        autoAdvance = enabled
        prefs.edit { putBoolean(KEY_AUTO_ADVANCE, enabled) }
        scheduleSave()
    }

    fun updateNormalizeAudio(enabled: Boolean) {
        normalizeAudio = enabled
        prefs.edit { putBoolean(KEY_NORMALIZE, enabled) }
        scheduleSave()
    }

    fun updateVolumeKeyBoost(enabled: Boolean) {
        volumeKeyBoost = enabled
        prefs.edit { putBoolean(KEY_VOLUME_KEY_BOOST, enabled) }
        scheduleSave()
    }

    fun updateOwnVolumeBar(enabled: Boolean) {
        ownVolumeBar = enabled
        prefs.edit { putBoolean(KEY_OWN_VOLUME_BAR, enabled) }
        scheduleSave()
    }

    fun updateShuffled(enabled: Boolean) {
        shuffled = enabled
        prefs.edit { putBoolean(KEY_SHUFFLED, enabled) }
        scheduleSave()
    }

    /** Sıra seçimi; yedekteki eski "karışık mı" bilgisi de güncel kalır */
    fun updateSortOrder(order: SortOrder) {
        sortOrder = order
        prefs.edit { putString(KEY_SORT_ORDER, order.name) }
        updateShuffled(order.mixed)
    }

    fun markTutorialSeen() {
        tutorialSeen = true
        prefs.edit { putBoolean(KEY_TUTORIAL_SEEN, true) }
    }

    /** İpucu görüldü ya da yapıldı, bir daha çıkmaz; sonuncusuyla ipuçları biter */
    fun markHintSeen(hint: PlayerHint) {
        if (hint in hintsSeen) return
        hintsSeen = hintsSeen + hint
        prefs.edit { putStringSet(KEY_HINTS_SEEN, hintsSeen.mapTo(HashSet()) { it.name }) }
        if (hintsSeen.size == PlayerHint.entries.size) markTutorialSeen()
    }

    /** İlk açılış: içerik türü sorulmadan [mode] ile başlar. Seçim sayılmaz; yedekteki seçim geri gelebilir */
    fun startWith(mode: MediaMode) {
        mediaMode = mode
        prefs.edit {
            putString(KEY_MEDIA_MODE, mode.name)
            putBoolean(KEY_TUTORIAL_SEEN, tutorialSeen)
        }
    }

    /** "Bugünün makarası"nın son seçimi; her içerik türünün kendi makarası var */
    fun dailyPicks(mode: MediaMode): DailyPicks? = DailyPicks.decode(prefs.getString(KEY_DAILY + mode.name, null))

    fun saveDailyPicks(mode: MediaMode, picks: DailyPicks) = prefs.edit { putString(KEY_DAILY + mode.name, picks.encode()) }

    fun updateMediaMode(mode: MediaMode) {
        mediaMode = mode
        mediaModeAsked = true
        prefs.edit {
            putString(KEY_MEDIA_MODE, mode.name)
            putBoolean(KEY_MEDIA_MODE_ASKED, true)
        }
        scheduleSave()
    }

    fun updateThemeMode(mode: ThemeMode) {
        themeMode = mode
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        scheduleSave()
    }

    fun updateLeftHoldAction(action: EdgeHoldAction) {
        leftHoldAction = action
        prefs.edit { putString(KEY_LEFT_HOLD, action.name) }
        scheduleSave()
    }

    fun updateRightHoldAction(action: EdgeHoldAction) {
        rightHoldAction = action
        prefs.edit { putString(KEY_RIGHT_HOLD, action.name) }
        scheduleSave()
    }

    /** Uygulama arka plana geçerken bekleyen kaydı hemen yapar. */
    fun flush() {
        if (saveJob?.isActive != true) return
        saveJob?.cancel()
        scope.launch(NonCancellable) { save() }
    }

    // Art arda gelen değişiklikler (ör. hızlı beğeniler) tek kayıtta yazılsın
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(1500)
            save()
        }
    }

    /** Okunan veriyi şimdikilerle birleştirir: en çok izlenme, en son değişen beğeni */
    private fun absorb(saved: SavedData) {
        saved.videos.forEach { (key, other) -> stats[key] = merge(stat(key), other) }
        synchronized(historyLock) {
            saved.days.forEach { (date, counts) ->
                val day = days.getOrPut(date) { HashMap() }
                counts.forEach { (key, n) -> day[key] = maxOf(day[key] ?: 0, n) }
            }
            activeDays += saved.activeDays
        }
        saved.cleaned.forEach { (date, bytes) -> cleaned[date] = maxOf(cleaned[date] ?: 0L, bytes) }
        saved.trash.forEach { t -> if (trashed.none { it.id == t.id }) trashed += t }
        // Aynı başarım iki kayıtta da açılmışsa ilk açıldığı an geçerli
        saved.achievements.forEach { (id, at) -> unlocked[id] = minOf(unlocked[id] ?: at, at) }
        saved.hiddenAlbums.forEach { id -> if (id !in hiddenAlbums) hiddenAlbums += id }
        // Listeler parça parça birleşmez: en son değişen kayıt olduğu gibi geçerli
        if (saved.playlistsChangedAt > playlistsChangedAt) {
            playlists.clear()
            playlists += saved.playlists
            playlistsChangedAt = saved.playlistsChangedAt
        }
        if (!mediaModeAsked && saved.mediaMode != null) {
            mediaMode = saved.mediaMode
            mediaModeAsked = true
            prefs.edit {
                putString(KEY_MEDIA_MODE, saved.mediaMode.name)
                putBoolean(KEY_MEDIA_MODE_ASKED, true)
            }
        }
        if (prefs.getString(KEY_THEME_MODE, null) == null && saved.themeMode != null) {
            themeMode = saved.themeMode
            prefs.edit { putString(KEY_THEME_MODE, saved.themeMode.name) }
        }
        if (prefs.getString(KEY_LEFT_HOLD, null) == null && saved.leftHoldAction != null) {
            leftHoldAction = saved.leftHoldAction
            prefs.edit { putString(KEY_LEFT_HOLD, saved.leftHoldAction.name) }
        }
        if (prefs.getString(KEY_RIGHT_HOLD, null) == null && saved.rightHoldAction != null) {
            rightHoldAction = saved.rightHoldAction
            prefs.edit { putString(KEY_RIGHT_HOLD, saved.rightHoldAction.name) }
        }
        // Bu telefonda hiç seçilmemişse yedekteki seçim geçerli (yeniden kurulumdan sonra)
        if (!prefs.contains(KEY_SHUFFLED) && saved.shuffled != null) {
            shuffled = saved.shuffled
            prefs.edit { putBoolean(KEY_SHUFFLED, saved.shuffled) }
        }
        if (!prefs.contains(KEY_SORT_ORDER)) {
            saved.sortOrder?.let { prefs.edit { putString(KEY_SORT_ORDER, it.name) } }
            sortOrder = startSortOrder(saved.sortOrder?.name, shuffled)
        }
        if (!prefs.contains(KEY_BG_PLAY) && saved.backgroundPlay != null) {
            backgroundPlay = saved.backgroundPlay
            prefs.edit { putBoolean(KEY_BG_PLAY, saved.backgroundPlay) }
        }
        if (!prefs.contains(KEY_AUTO_ADVANCE) && saved.autoAdvance != null) {
            autoAdvance = saved.autoAdvance
            prefs.edit { putBoolean(KEY_AUTO_ADVANCE, saved.autoAdvance) }
        }
        if (!prefs.contains(KEY_NORMALIZE) && saved.normalizeAudio != null) {
            normalizeAudio = saved.normalizeAudio
            prefs.edit { putBoolean(KEY_NORMALIZE, saved.normalizeAudio) }
        }
        if (!prefs.contains(KEY_VOLUME_KEY_BOOST) && saved.volumeKeyBoost != null) {
            volumeKeyBoost = saved.volumeKeyBoost
            prefs.edit { putBoolean(KEY_VOLUME_KEY_BOOST, saved.volumeKeyBoost) }
        }
        if (!prefs.contains(KEY_OWN_VOLUME_BAR) && saved.ownVolumeBar != null) {
            ownVolumeBar = saved.ownVolumeBar
            prefs.edit { putBoolean(KEY_OWN_VOLUME_BAR, saved.ownVolumeBar) }
        }
        historyRevision++
    }

    private suspend fun save() {
        val json = toJson(
            SavedData(
                stats.toMap(), days.mapValues { it.value.toMap() }, activeDays.toSet(), cleaned.toMap(), trashed.toList(),
                unlocked.toMap(), hiddenAlbums.toSet(),
                mediaMode = if (mediaModeAsked) mediaMode else null,
                themeMode = themeMode,
                leftHoldAction = leftHoldAction,
                rightHoldAction = rightHoldAction,
                shuffled = shuffled,
                // Seçilmemişse yazılmaz: varsayılan sıra değişince seçim sanılmasın
                sortOrder = if (prefs.contains(KEY_SORT_ORDER)) sortOrder else null,
                backgroundPlay = backgroundPlay,
                autoAdvance = autoAdvance,
                normalizeAudio = normalizeAudio,
                volumeKeyBoost = volumeKeyBoost,
                ownVolumeBar = ownVolumeBar,
                playlists = playlists.toList(),
                playlistsChangedAt = playlistsChangedAt,
            ),
        )
        val target = folder
        val written: Result<DataFolder>? = withContext(Dispatchers.IO) {
            writeLocal(json)
            target?.let { writeToFolder(it, json) }
        }
        written?.onSuccess { usedFolder ->
            if (usedFolder.dirId != target?.dirId) {
                folder = usedFolder
                prefs.edit { putString(KEY_DIR, usedFolder.dirId) }
            }
            lastFolderSave = System.currentTimeMillis()
            prefs.edit { putLong(KEY_LAST_SAVE, lastFolderSave) }
            folderError = null
        }?.onFailure {
            folderError = str(R.string.err_folder_write)
        }
    }

    /** Klasöre yazar; GaleriReels klasörü silinmişse bir kez yeniden açıp dener. */
    private fun writeToFolder(target: DataFolder, json: String): Result<DataFolder> =
        runCatching {
            target.writeData(appContext, json)
            target
        }.recoverCatching {
            DataFolder.open(appContext, target.treeUri).also { it.writeData(appContext, json) }
        }.onSuccess {
            if (!readmeChecked) {
                runCatching { it.writeReadmeIfMissing(appContext) }
                readmeChecked = true
            }
        }

    private fun restoreFolder(): DataFolder? {
        val tree = prefs.getString(KEY_TREE, null)?.let(Uri::parse) ?: return null
        val dirId = prefs.getString(KEY_DIR, null) ?: return null
        // Kullanıcı izni telefon ayarlarından kaldırmış olabilir
        val granted = appContext.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isWritePermission }
        return if (granted) DataFolder.restore(tree, dirId) else null
    }

    private fun readLocal(): SavedData? {
        if (!localFile.baseFile.exists()) return null
        return runCatching { parse(localFile.readFully().toString(Charsets.UTF_8)) }.getOrNull()
    }

    private fun writeLocal(json: String) {
        val out = localFile.startWrite()
        try {
            out.write(json.toByteArray(Charsets.UTF_8))
            localFile.finishWrite(out)
        } catch (e: Exception) {
            localFile.failWrite(out)
        }
    }

    internal companion object {
        const val MAX_PLAYLIST_NAME = 40
        const val KEY_TREE = "tree_uri"
        const val KEY_DIR = "dir_id"
        const val KEY_DISMISSED = "prompt_dismissed"
        const val KEY_LAST_SAVE = "last_folder_save"
        const val KEY_BG_PLAY = "background_play"
        const val KEY_AUTO_ADVANCE = "auto_advance"
        const val KEY_NORMALIZE = "normalize_audio"
        const val KEY_VOLUME_KEY_BOOST = "volume_key_boost"
        const val KEY_OWN_VOLUME_BAR = "own_volume_bar"
        const val KEY_SHUFFLED = "shuffled"
        const val KEY_SORT_ORDER = "sort_order"
        const val KEY_MEDIA_MODE = "media_mode"
        const val KEY_MEDIA_MODE_ASKED = "media_mode_asked"
        const val KEY_TUTORIAL_SEEN = "tutorial_seen"
        const val KEY_HINTS_SEEN = "hints_seen"
        const val KEY_DAILY = "daily_"
        const val PREFS = "data_folder"
        const val KEY_MEMORIES_NOTIFY = "memories_notify"
        const val KEY_NOTIFY_ASKED = "notify_asked"
        const val KEY_SEASONAL = "seasonal_effects"
        const val KEY_THEME_MODE = "theme_mode"
        const val KEY_LEFT_HOLD = "left_hold_action"
        const val KEY_RIGHT_HOLD = "right_hold_action"

        private val dayFormat = DateTimeFormatter.ISO_LOCAL_DATE

        fun today(): String = LocalDate.now().format(dayFormat)

        fun dayOf(millis: Long): String =
            Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(dayFormat)

        fun computeBestStreak(activeDays: Set<String>): Int {
            var best = 0
            var run = 0
            var previous: LocalDate? = null
            for (day in activeDays.mapNotNull { runCatching { LocalDate.parse(it, dayFormat) }.getOrNull() }.sorted()) {
                run = if (previous != null && previous.plusDays(1) == day) run + 1 else 1
                best = maxOf(best, run)
                previous = day
            }
            return best
        }

        fun computeCurrentStreak(activeDays: Set<String>, today: LocalDate = LocalDate.now()): Int {
            val parsed = activeDays.mapNotNullTo(HashSet()) { runCatching { LocalDate.parse(it, dayFormat) }.getOrNull() }
            var cursor = when {
                today in parsed -> today
                today.minusDays(1) in parsed -> today.minusDays(1)
                else -> return 0
            }
            var streak = 0
            while (cursor in parsed) {
                streak++
                cursor = cursor.minusDays(1)
            }
            return streak
        }

        fun toJson(data: SavedData): String {
            val videos = JSONObject()
            for ((key, s) in data.videos) {
                if (!s.liked && s.views == 0 && s.likeChangedAt == 0L) continue
                videos.put(
                    key,
                    JSONObject()
                        .put("liked", s.liked)
                        .put("likes", s.likes)
                        .put("likeChangedAt", s.likeChangedAt)
                        .put("views", s.views)
                        .put("lastViewedAt", s.lastViewedAt),
                )
            }
            val days = JSONObject()
            for ((date, counts) in data.days.toSortedMap()) {
                days.put(date, JSONObject(counts as Map<*, *>))
            }
            return JSONObject()
                .put("app", "Galeri Reels")
                .put("format", 2)
                .put("updatedAt", System.currentTimeMillis())
                .put("videos", videos)
                .put("days", days)
                .put("activeDays", JSONArray(data.activeDays.sorted()))
                .put("cleaned", JSONObject(data.cleaned.toSortedMap() as Map<*, *>))
                .put("achievements", JSONObject(data.achievements.toSortedMap() as Map<*, *>))
                .put("hiddenAlbums", JSONArray(data.hiddenAlbums.sorted()))
                .apply {
                    data.mediaMode?.let { put("mediaMode", it.name) }
                    data.themeMode?.let { put("themeMode", it.name) }
                    data.leftHoldAction?.let { put("leftHoldAction", it.name) }
                    data.rightHoldAction?.let { put("rightHoldAction", it.name) }
                    data.shuffled?.let { put("shuffled", it) }
                    data.sortOrder?.let { put("sortOrder", it.name) }
                    data.backgroundPlay?.let { put("backgroundPlay", it) }
                    data.autoAdvance?.let { put("autoAdvance", it) }
                    data.normalizeAudio?.let { put("normalizeAudio", it) }
                    data.volumeKeyBoost?.let { put("volumeKeyBoost", it) }
                    data.ownVolumeBar?.let { put("ownVolumeBar", it) }
                    // Hiç liste açılmadıysa dosyada yer kaplamasın
                    if (data.playlistsChangedAt > 0) {
                        put(
                            "playlists",
                            JSONObject()
                                .put("changedAt", data.playlistsChangedAt)
                                .put(
                                    "lists",
                                    JSONArray(
                                        data.playlists.map {
                                            JSONObject()
                                                .put("id", it.id)
                                                .put("name", it.name)
                                                .put("keys", JSONArray(it.keys))
                                        }
                                    ),
                                ),
                        )
                    }
                }
                .put(
                    "trash",
                    JSONArray(
                        data.trash.map {
                            JSONObject()
                                .put("id", it.id)
                                .put("key", it.key)
                                .put("name", it.name)
                                .put("bytes", it.bytes)
                                .put("at", it.at)
                                .put("isPhoto", it.isPhoto)
                        },
                    ),
                )
                .toString(2)
        }

        fun parse(text: String): SavedData {
            val root = JSONObject(text)
            val videos = root.optJSONObject("videos")
            val videoStats = videos?.keys()?.asSequence()?.associateWith { key ->
                val o = videos.getJSONObject(key)
                val liked = o.optBoolean("liked")
                VideoStat(
                    liked = liked,
                    // 1.3 öncesi dosyalarda sayı yok; beğenilmişse bir beğeni
                    likes = o.optInt("likes", if (liked) 1 else 0),
                    likeChangedAt = o.optLong("likeChangedAt"),
                    views = o.optInt("views"),
                    lastViewedAt = o.optLong("lastViewedAt"),
                )
            }.orEmpty()
            // 0.4'ün dosyalarında (format 1) günlük geçmiş yok
            val days = root.optJSONObject("days")
            val dayCounts = days?.keys()?.asSequence()?.associateWith { date ->
                val o = days.getJSONObject(date)
                o.keys().asSequence().associateWith { key -> o.optInt(key) }
            }.orEmpty()
            val active = root.optJSONArray("activeDays")
            val activeDays = (0 until (active?.length() ?: 0)).map { active!!.getString(it) }.toSet()
            val cleanedJson = root.optJSONObject("cleaned")
            val cleaned = cleanedJson?.keys()?.asSequence()?.associateWith { cleanedJson.optLong(it) }.orEmpty()
            val trashJson = root.optJSONArray("trash")
            val trash = (0 until (trashJson?.length() ?: 0)).map { i ->
                val o = trashJson!!.getJSONObject(i)
                TrashedVideo(
                    o.optLong("id"),
                    o.optString("key"),
                    o.optString("name"),
                    o.optLong("bytes"),
                    o.optLong("at"),
                    o.optBoolean("isPhoto"),
                )
            }
            val achievementsJson = root.optJSONObject("achievements")
            val achievements = achievementsJson?.keys()?.asSequence()?.associateWith { achievementsJson.optLong(it) }.orEmpty()
            val hiddenJson = root.optJSONArray("hiddenAlbums")
            val hiddenAlbums = (0 until (hiddenJson?.length() ?: 0)).map { hiddenJson!!.getString(it) }.toSet()
            val mediaMode = root.optString("mediaMode", "").let { name -> MediaMode.entries.firstOrNull { it.name == name } }
            val themeMode = root.optString("themeMode", "").let { name -> ThemeMode.entries.firstOrNull { it.name == name } }
            val leftHoldAction = root.optString("leftHoldAction", "").let { name -> EdgeHoldAction.entries.firstOrNull { it.name == name } }
            val rightHoldAction = root.optString("rightHoldAction", "").let { name -> EdgeHoldAction.entries.firstOrNull { it.name == name } }
            fun flag(name: String): Boolean? = if (root.has(name)) root.optBoolean(name) else null
            val playlistsJson = root.optJSONObject("playlists")
            val listsJson = playlistsJson?.optJSONArray("lists")
            val playlists = (0 until (listsJson?.length() ?: 0)).mapNotNull { i ->
                val o = listsJson!!.optJSONObject(i) ?: return@mapNotNull null
                val keysJson = o.optJSONArray("keys")
                Playlist(
                    id = o.optString("id").ifEmpty { return@mapNotNull null },
                    name = o.optString("name"),
                    keys = (0 until (keysJson?.length() ?: 0)).map { keysJson!!.getString(it) }.distinct(),
                )
            }
            return SavedData(
                videoStats, dayCounts, activeDays, cleaned, trash, achievements, hiddenAlbums,
                mediaMode, themeMode, leftHoldAction, rightHoldAction,
                shuffled = flag("shuffled"),
                sortOrder = root.optString("sortOrder", "").let { name -> SortOrder.entries.firstOrNull { it.name == name } },
                backgroundPlay = flag("backgroundPlay"),
                autoAdvance = flag("autoAdvance"),
                normalizeAudio = flag("normalizeAudio"),
                volumeKeyBoost = flag("volumeKeyBoost"),
                ownVolumeBar = flag("ownVolumeBar"),
                playlists = playlists,
                playlistsChangedAt = playlistsJson?.optLong("changedAt") ?: 0L,
            )
        }

        /** İki kaydı birleştirir: en çok izlenme, en son değişen beğeni */
        fun merge(a: VideoStat, b: VideoStat) = VideoStat(
            liked = if (b.likeChangedAt > a.likeChangedAt) b.liked else a.liked,
            likes = if (b.likeChangedAt > a.likeChangedAt) b.likes else a.likes,
            likeChangedAt = maxOf(a.likeChangedAt, b.likeChangedAt),
            views = maxOf(a.views, b.views),
            lastViewedAt = maxOf(a.lastViewedAt, b.lastViewedAt),
        )
    }
}
