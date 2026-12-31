package com.celtikarda.galerireels

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.celtikarda.galerireels.ui.formatMonth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class GalleryViewModel(app: Application) : AndroidViewModel(app) {

    /** Beğeniler ve izlenmeler; uygulama silinse de kalsın diye kullanıcının seçtiği klasöre de yazılır */
    val stats = StatsStore(app, viewModelScope).also { it.load() }
    /** GitHub'da yeni sürüm çıktı mı */
    val updates = UpdateChecker(app)
    /** Gizlenen klasörlerin PIN kilidi */
    val hiddenLock = HiddenLock(app)
    // Temizlikte silinince değişir; ekranlar yenilensin diye gözlenebilir
    private var allVideos by mutableStateOf<List<VideoItem>>(emptyList())
    private var allPhotos by mutableStateOf<List<VideoItem>>(emptyList())
    private val all: List<VideoItem>
        get() = itemsIn(stats.mediaMode, allVideos, allPhotos)
    private var folders by mutableStateOf<List<Album>>(emptyList())
    private var lastToken: Any? = null
    private var pendingVideoId: Long? = null
    /** Galeri yüklenince açılacak "Şununla aç" videosu */
    private var pendingExternal: Pair<Uri, String?>? = null
    /** En son açılan "Şununla aç" videosu; ekran yeniden kurulunca ikinci kez açılmasın */
    private var handledExternal: Uri? = null

    /**
     * Oynatıcı başka bir uygulamadan "Şununla aç" ile açıldı: geri tuşu uygulamanın ana ekranına değil,
     * gelinen uygulamaya döner.
     */
    var openedFromOutside by mutableStateOf(false)
        private set

    /** Gizlenen klasörler dışındaki görünür videolar */
    private val visibleVideos: List<VideoItem>
        get() {
            val hidden = stats.hiddenAlbums.toSet()
            return if (hidden.isEmpty()) all else all.filter { it.albumId !in hidden }
        }

    /** Gizlenen klasörler dışındaki görünür klasörler */
    private val visibleFolders: List<Album>
        get() {
            val hidden = stats.hiddenAlbums.toSet()
            return if (hidden.isEmpty()) folders else folders.filter { it.id !in hidden }
        }

    /** Ayarlar ekranında listelenecek gizlenmiş klasörler */
    val hiddenFolders: List<Album>
        get() {
            val hidden = stats.hiddenAlbums.toSet()
            return if (hidden.isEmpty()) emptyList() else folders.filter { it.id in hidden }
        }

    /** Açık klasörün videoları, açıldığı andaki haliyle (beğeni kaldırınca liste kaymasın) */
    private var source: List<VideoItem> = emptyList()

    var loaded by mutableStateOf(false)
        private set
    /** Reels sırası (seçim kaydedilir, uygulama yeniden açılınca da geçerli) */
    val sortOrder: SortOrder
        get() = stats.sortOrder
    var openAlbum by mutableStateOf<Album?>(null)
        private set

    /** Reels ekranında gösterilen sıra (karışık ya da yeniden eskiye) */
    var items by mutableStateOf<List<VideoItem>>(emptyList())
        private set

    /** Telefonun galerisinde favori olan videolar (galeri uygulamasıyla ortak liste) */
    var favoriteIds by mutableStateOf<Set<Long>>(emptySet())
        private set

    /** Seçili moddaki toplam öğe sayısı (gizlenenler dahil; izin ekranı kontrolü için) */
    val totalVideoCount: Int get() = all.size
    val allVideosCount: Int get() = allVideos.size
    val allPhotosCount: Int get() = allPhotos.size
    val totalAnyMediaCount: Int get() = allVideos.size + allPhotos.size
    val videoCount: Int get() = visibleVideos.size
    val folderCount: Int get() = visibleFolders.size

    /** Seçicideki sayılar: türe göre, gizlenen klasörler hariç */
    fun countIn(mode: MediaMode): Int {
        val hidden = stats.hiddenAlbums.toSet()
        val videos = if (mode == MediaMode.PHOTOS) 0 else allVideos.count { it.albumId !in hidden }
        val photos = if (mode == MediaMode.VIDEOS) 0 else allPhotos.count { it.albumId !in hidden }
        return videos + photos
    }

    fun setMediaMode(mode: MediaMode) {
        stats.updateMediaMode(mode)
        folders = buildFolders(all)
        refreshDaily()
        if (loaded) scanDuplicates()
    }

    /** Klasör seçme ekranı geçildi mi (kullanıcı eski kayıt klasörünü seçmeden başarım kontrolü yapılmaz) */
    val setupCompleted: Boolean
        get() = stats.loaded && (stats.folder != null || stats.folderPromptDismissed)

    /** Klasör seçildiğinde eski verileri yükler ve önceden kazanılmış başarımları bildirim çıkarmadan eşitler */
    suspend fun useFolder(treeUri: Uri): Result<Int> {
        val result = stats.useFolder(treeUri)
        if (result.isSuccess) {
            folders = buildFolders(all)
            checkAchievements(silent = true)
            stats.flush()
            startFirstRun()
            refreshDaily()
            if (loaded) scanDuplicates()
        }
        return result
    }

    /** Kullanıcı klasör seçmeyi "Şimdi değil" diyerek geçtiğinde mevcut galeri durumu sessizce eşitlenir */
    fun dismissFolderPrompt() {
        stats.dismissFolderPrompt()
        checkAchievements(silent = true)
        startFirstRun()
    }

    /** Önceki kurulumdan kalma yedek klasörü var (yalnız klasör seçilmemişken bakılır) */
    private var oldBackup by mutableStateOf(false)

    /**
     * Klasör ekranı açılsın mı: eski yedek varsa en başta, yoksa korunacak bir şey birikince.
     * Bir kez sorulur; "Şimdi değil" denirse Ayarlar'dan seçilir.
     */
    val askFolder: Boolean
        get() = !setupCompleted && stats.loaded && (oldBackup || worthBackingUp(stats.totalLikes, stats.watchedVideos))

    /** İlk açılış: bir şey sorulmadan "Senin için" sırasının ilk videosu oynar */
    private fun startFirstRun() {
        if (!loaded || askFolder || !stats.neverStarted || totalAnyMediaCount == 0) return
        stats.startWith(startMode(allVideos.size, allPhotos.size))
        folders = buildFolders(all)
        refreshDaily()
        val asked = pendingVideoId != null || pendingExternal != null
        if (!stats.tutorialSeen && !asked) albumTiles().firstOrNull { it.id == Album.ALL }?.let(::open)
    }

    /** Aynı token ile tekrar çağrılırsa (ör. ekran döndüğünde) yeniden yüklemez. */
    fun load(token: Any) {
        if (token == lastToken) return
        lastToken = token
        viewModelScope.launch {
            allVideos = MediaRepository.loadVideos(getApplication())
            allPhotos = MediaRepository.loadPhotos(getApplication())
            folders = buildFolders(all)
            favoriteIds = (allVideos + allPhotos).filter { it.favorite }.mapTo(HashSet()) { it.id }
            stats.awaitLoaded()
            migrateOldLikes()
            if (!setupCompleted) oldBackup = withContext(Dispatchers.IO) { DataFolder.suggestedExists() }
            refreshDaily()
            loaded = true
            startFirstRun()
            checkAchievements()
            pendingVideoId?.let { openVideo(it) }
            pendingExternal?.let { (uri, type) -> openExternal(uri, type) }
            scanDuplicates()
        }
    }

    /** Ekrandaki kutucuklar: Tüm videolar/fotoğraflar, Favoriler, Beğendiklerin, sonra klasörler */
    fun albumTiles(): List<Album> {
        val visible = visibleVideos
        if (visible.isEmpty()) return emptyList()
        val liked = visible.filter { isLiked(it) }
        val favorites = visible.filter { isFavorite(it) }
        val allTitle = when (stats.mediaMode) {
            MediaMode.VIDEOS -> str(R.string.all_videos)
            MediaMode.PHOTOS -> str(R.string.all_photos)
            MediaMode.ALL -> str(R.string.all_media)
        }
        return buildList {
            add(Album(Album.ALL, allTitle, visible.size, visible.first()))
            if (favorites.isNotEmpty()) add(Album(Album.FAVORITES, str(R.string.favorites), favorites.size, favorites.first()))
            if (liked.isNotEmpty()) add(Album(Album.LIKED, str(R.string.liked), liked.size, liked.first()))
            addAll(visibleFolders)
        }
    }

    /** Klasörü ana ekrandan, Tüm videolar'dan, Tarihte bugün'den ve Temizlik'ten gizler */
    fun hideAlbum(albumId: String) {
        stats.hideAlbum(albumId)
        refreshDaily()
        checkAchievements()
        scanDuplicates()
    }

    /** Gizlenen klasörü tekrar görünür yapar */
    fun unhideAlbum(albumId: String) {
        stats.unhideAlbum(albumId)
        refreshDaily()
        scanDuplicates()
    }

    /** Tüm gizlenen klasörleri tekrar görünür yapar */
    fun unhideAllAlbums() {
        stats.unhideAllAlbums()
        refreshDaily()
        scanDuplicates()
    }

    fun isFavorite(item: VideoItem): Boolean = item.id in favoriteIds

    // --- Kendi listelerin

    /**
     * Listedeki videolar, eklenme sırasıyla. Telefondan silinenler, şu anki moda uymayanlar
     * (ör. Fotoğraflar modunda videolar) ve gizli klasördekiler atlanır.
     */
    fun playlistItems(list: Playlist): List<VideoItem> {
        val byKey = HashMap<String, VideoItem>()
        visibleVideos.forEach { byKey.putIfAbsent(it.key, it) }
        return list.keys.mapNotNull { byKey[it] }
    }

    /** Listeler sekmesindeki kutu: kapak listeye en son eklenen; boş listede kapak yok */
    fun playlistAlbum(list: Playlist): Album? {
        val items = playlistItems(list)
        val cover = items.lastOrNull() ?: return null
        return Album(Album.PLAYLIST_PREFIX + list.id, list.name, items.size, cover)
    }

    /** Galeriyi baştan okur (ör. çöp kutusundan geri getirilenler görünsün diye) */
    fun reloadVideos() {
        if (!loaded) return
        viewModelScope.launch {
            allVideos = MediaRepository.loadVideos(getApplication())
            allPhotos = MediaRepository.loadPhotos(getApplication())
            folders = buildFolders(all)
            favoriteIds = (allVideos + allPhotos).filter { it.favorite }.mapTo(HashSet()) { it.id }
            refreshDaily()
            startFirstRun() // ilk açılışta galeri boştuysa
            scanDuplicates()
        }
    }

    /**
     * Uygulamaya dönülünce: arada çekilen, indirilen ya da silinen bir şey varsa galeri yeniden okunur.
     * Eskiden yeni video, uygulama tamamen kapatılıp açılana kadar görünmüyordu.
     */
    fun refreshGallery() {
        if (!loaded) return
        viewModelScope.launch {
            val now = MediaRepository.allIds(getApplication()) ?: return@launch
            val known = (allVideos + allPhotos).mapTo(HashSet()) { it.id }
            if (now != known) reloadVideos()
        }
    }

    // --- Temizlik

    /** Temizlikte "silinecek" diye işaretlenenler (henüz silinmedi) */
    var cleanupMarked by mutableStateOf<List<VideoItem>>(emptyList())
        private set

    /** Algısal görüntü özeti (dHash) ile tespit edilen fazlalık kopya videolar */
    var duplicateCopies by mutableStateOf<List<VideoItem>>(emptyList())
        private set

    private fun scanDuplicates() {
        val snapshot = visibleVideos
        val keepKeys = snapshot.filter { isLiked(it) || isFavorite(it) }.mapTo(HashSet()) { it.key }
        viewModelScope.launch {
            val found = DuplicateFinder.findExtraCopies(getApplication(), snapshot, keepKeys)
            val currentIds = visibleVideos.mapTo(HashSet()) { it.id }
            duplicateCopies = found.filter { it.id in currentIds && !isLiked(it) && !isFavorite(it) }
        }
        scanBlurry(snapshot.filter { it.isPhoto })
    }

    // --- Akıllı temizlik

    /** Keskinliği ölçülüp bulanık bulunan fotoğraflar (tarama sürerken azar azar dolar) */
    var blurryPhotos by mutableStateOf<List<VideoItem>>(emptyList())
        private set
    private var blurJob: kotlinx.coroutines.Job? = null

    private fun scanBlurry(photos: List<VideoItem>) {
        blurJob?.cancel()
        if (photos.isEmpty()) {
            blurryPhotos = emptyList()
            return
        }
        blurJob = viewModelScope.launch {
            val found = SmartCleanup.findBlurry(getApplication(), photos) { partial ->
                viewModelScope.launch { blurryPhotos = partial }
            }
            blurryPhotos = found
        }
    }

    /** Akıllı temizlik kategorileri: çok kısa, ekran görüntüsü/kaydı, WhatsApp, bulanık */
    fun smartGroups(): Map<SmartCategory, List<VideoItem>> {
        val candidates = cleanupCandidates()
        val ids = candidates.mapTo(HashSet()) { it.id }
        val dupIds = duplicateCopies.mapTo(HashSet()) { it.id }
        return SmartCleanup.quickGroups(candidates, dupIds) +
            (SmartCategory.BLURRY to blurryPhotos.filter { it.id in ids })
    }

    /** Bir akıllı temizlik kategorisiyle temizlik modunu başlatır */
    fun openSmartCleanup(category: SmartCategory) {
        val list = smartGroups()[category].orEmpty()
        if (list.isEmpty()) return
        source = list
        items = list
        cleanupMarked = emptyList()
        openAlbum = Album(Album.CLEANUP, category.title, list.size, list.first())
    }

    /** Sadece tespit edilen kopya/benzer içeriklerle temizlik modunu başlatır */
    fun openDuplicateCleanup() {
        val copies = duplicateCopies.filter { !isLiked(it) && !isFavorite(it) }
        if (copies.isEmpty()) return
        source = copies
        items = copies
        cleanupMarked = emptyList()
        val title = when (stats.mediaMode) {
            MediaMode.VIDEOS -> str(R.string.dup_videos)
            MediaMode.PHOTOS -> str(R.string.dup_photos)
            MediaMode.ALL -> str(R.string.dup_media)
        }
        openAlbum = Album(Album.CLEANUP, title, copies.size, copies.first())
    }

    /** Silinmeye aday olanlar: beğenilen, favori ve gizlenen klasörlerdeki videolar temizlikte gösterilmez */
    private fun cleanupCandidates(): List<VideoItem> = visibleVideos.filter { !isLiked(it) && !isFavorite(it) }

    /** Hiç izlenmemiş (beğenilmemiş, favori olmayan) videolar */
    fun unwatched(): List<VideoItem> = cleanupCandidates().filter { viewsOf(it) == 0 }

    /** [firstIds]: sadece test için, bu videolar en başa alınır */
    fun openCleanup(firstIds: List<Long> = emptyList()) {
        // Önce hiç izlemediklerin, sonra izlediklerin; ikisi de en çok yer kaplayandan başlar
        val sorted = cleanupCandidates().sortedWith(compareBy<VideoItem> { viewsOf(it) > 0 }.thenByDescending { it.sizeBytes })
        source = sorted.filter { it.id in firstIds } + sorted.filter { it.id !in firstIds }
        if (source.isEmpty()) return
        items = source
        cleanupMarked = emptyList()
        openAlbum = Album(Album.CLEANUP, str(R.string.cleanup), source.size, source.first())
    }

    /** Sola kaydırıldı: silinecekler listesine girer, sıradaki video gelir */
    fun markForCleanup(item: VideoItem) {
        if (item in cleanupMarked) return
        cleanupMarked = cleanupMarked + item
        items = items - item
    }

    /** Son işareti kaldırır; video [index] sırasına (ekrandaki yere) geri konur */
    fun undoLastMark(index: Int) {
        val last = cleanupMarked.lastOrNull() ?: return
        cleanupMarked = cleanupMarked.dropLast(1)
        items = items.toMutableList().apply { add(index.coerceIn(0, size), last) }
    }

    fun clearCleanupMarks() {
        cleanupMarked = emptyList()
    }

    // --- Silme modu: normal bir klasörde, izlerken temizlik davranışı

    var deleteMode by mutableStateOf(false)
        private set

    /** Silme modunda seçili filtre çipi; yoksa klasörün tamamı */
    var deleteFilter by mutableStateOf<DeleteFilter?>(null)
        private set

    /** Mod açılmadan önceki sıra: çıkınca (ve filtre kaldırılınca) bu sıraya dönülür */
    private var itemsBeforeDeleteMode: List<VideoItem> = emptyList()

    fun enterDeleteMode() {
        if (deleteMode) return
        itemsBeforeDeleteMode = items
        cleanupMarked = emptyList()
        deleteFilter = null
        deleteMode = true
    }

    /** İşaretler bırakılır, eski sıraya dönülür; ekrandaki videonun yeni indeksini döndürür */
    fun exitDeleteMode(currentId: Long?): Int {
        if (!deleteMode) return 0
        deleteMode = false
        deleteFilter = null
        cleanupMarked = emptyList()
        items = itemsBeforeDeleteMode.filter { it.id in liveIds() }
        itemsBeforeDeleteMode = emptyList()
        return items.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    }

    /**
     * Filtre çipi: ekrandaki video başta kalır, filtreye uyanlar arkasından gelir.
     * Aynı çipe tekrar basınca filtre kalkar. Ekrandaki videonun yeni indeksini döndürür.
     */
    fun toggleDeleteFilter(filter: DeleteFilter, currentId: Long?): Int {
        deleteFilter = if (deleteFilter == filter) null else filter
        val marked = cleanupMarked.mapTo(HashSet()) { it.id }
        val base = itemsBeforeDeleteMode.filter { it.id !in marked && it.id in liveIds() }
        val current = base.firstOrNull { it.id == currentId }
        items = when (val f = deleteFilter) {
            null -> base
            else -> {
                val matching = base.filter { it.id != currentId && f.matches(it, viewsOf(it)) }
                val ordered = if (f == DeleteFilter.LARGEST) matching.sortedByDescending { it.sizeBytes } else matching
                listOfNotNull(current) + ordered
            }
        }
        return items.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    }

    private fun liveIds(): Set<Long> = all.mapTo(HashSet()) { it.id }

    /** İşaretlenenler çöp kutusuna taşındı */
    fun onTrashed(videos: List<VideoItem>) {
        stats.recordTrashed(videos)
        val ids = videos.mapTo(HashSet()) { it.id }
        allVideos = allVideos.filter { it.id !in ids }
        allPhotos = allPhotos.filter { it.id !in ids }
        duplicateCopies = duplicateCopies.filter { it.id !in ids }
        blurryPhotos = blurryPhotos.filter { it.id !in ids }
        folders = buildFolders(all)
        cleanupMarked = emptyList()
        refreshDaily()
        checkAchievements()
    }

    /** Favori isteği telefon tarafından onaylandı (ya da onay gerekmedi) */
    fun setFavorite(item: VideoItem, favorite: Boolean) {
        favoriteIds = if (favorite) favoriteIds + item.id else favoriteIds - item.id
        checkAchievements()
    }

    /** Uygulamaya dönülünce: favoriler galeri uygulamasından değişmiş olabilir */
    fun refreshFavorites() {
        if (!loaded) return
        viewModelScope.launch {
            favoriteIds = MediaRepository.favoriteIds(getApplication())
            checkAchievements()
        }
    }

    // --- Son izlenenler

    /** En son izlenen videolar, yeniden eskiye (gizli klasörler hariç) */
    fun recentVideos(limit: Int): List<VideoItem> {
        val byKey = visibleVideos.associateBy { it.key }
        return stats.recentKeys(limit).mapNotNull { byKey[it] }
    }

    /** "Son izlediklerin"i dokunulan videodan başlatır */
    fun openRecent(first: VideoItem) {
        val recent = recentVideos(200)
        if (recent.isEmpty()) return
        source = recent
        items = startingAt(recent, first)
        openAlbum = Album(Album.RECENT, str(if (stats.mediaMode == MediaMode.PHOTOS) R.string.recent_photos else R.string.recent), recent.size, first)
    }

    // --- Makara ana ekranı

    /** Ana ekranın verisi; arka planda da çağrılabilir (okuduğu her şey Compose durumu ya da kilitli) */
    fun homeData(): HomeData {
        val memories = memories()
        val tiles = albumTiles()
        val special = setOf(Album.ALL, Album.FAVORITES, Album.LIKED)
        return HomeData(
            mode = stats.mediaMode,
            counts = MediaMode.entries.associateWith(::countIn),
            collections = tiles.filter { it.id in special },
            folders = tiles.filter { it.id !in special },
            hiddenCount = hiddenFolders.size,
            recap = monthlyRecap(),
            yearRecap = recapYearFor(LocalDate.now())?.let(::yearRecap),
            memories = memories,
            today = todayReel(memories),
            reels = monthReels(),
            mosaic = mostWatched(),
            mostLiked = mostLiked(),
            years = years(),
            recent = recentVideos(15).map { RecentItem(it, viewsOf(it)) },
            // Bir öğe birden çok listede olabilir, bir kez sayılır
            freeable = if (MediaActions.trashSupported) {
                (unwatched() + duplicateCopies + smartGroups().values.flatten()).distinctBy { it.id }.sumOf { it.sizeBytes }
            } else 0L,
        )
    }

    /** Kaldığın yer kayıtları (oynatıcı kendi örneğini kullanır; aynı SharedPreferences) */
    val resume = ResumeStore(app)

    /** En son yarıda bırakılan uzun video ve konumu; fotoğraf modunda ya da kayıt yoksa null */
    fun resumeCandidate(): Pair<VideoItem, Long>? {
        if (stats.mediaMode == MediaMode.PHOTOS) return null
        return latestResume(resume.entries(), visibleVideos.associateBy { it.key })
    }

    /** Kaldığın yerdeki videoyu "Son izlediklerin" listesinin başında açar */
    fun openResume() {
        val (video, _) = resumeCandidate() ?: return
        val recent = recentVideos(200).filter { it.id != video.id }
        source = listOf(video) + recent
        items = source
        openAlbum = Album(Album.RECENT, str(R.string.recent), source.size, video)
    }

    /** Ay makarası (en yeni ay önce) */
    fun monthReels(): List<MonthReel> = com.celtikarda.galerireels.monthReels(visibleVideos)

    /** Bir ay makarasını dokunulan videodan başlatır */
    fun openMonth(reel: MonthReel, first: VideoItem) {
        if (reel.items.isEmpty()) return
        source = reel.items
        items = startingAt(reel.items, first)
        openAlbum = Album(Album.MONTH_REEL, formatMonth(reel.month), reel.items.size, first)
    }

    /** "En çok sarılanlar" mozaiği */
    fun mostWatched(): List<MosaicTile> = com.celtikarda.galerireels.mostWatched(visibleVideos, ::viewsOf)

    /** En çok izlenenleri dokunulan videodan başlatır */
    fun openMostWatched(first: VideoItem) {
        val list = com.celtikarda.galerireels.mostWatched(visibleVideos, ::viewsOf, limit = 200).map { it.video }
        if (list.isEmpty()) return
        source = list
        items = startingAt(list, first)
        openAlbum = Album(Album.MOST_WATCHED, str(if (stats.mediaMode == MediaMode.PHOTOS) R.string.most_watched_photos else R.string.most_watched), list.size, first)
    }

    /** Sevdiklerim: en çok beğenilenler */
    fun mostLiked(limit: Int = 20): List<VideoItem> = com.celtikarda.galerireels.mostLiked(visibleVideos, ::likesOf, limit)

    /** En çok beğenilenleri dokunulan videodan başlatır */
    fun openMostLiked(first: VideoItem) {
        val list = mostLiked(200)
        if (list.isEmpty()) return
        source = list
        items = startingAt(list, first)
        openAlbum = Album(Album.LIKED, str(R.string.most_liked), list.size, first)
    }

    /** Yıl şeridindeki yıllar (tek yıl varsa boş) */
    fun years(): List<Int> = yearsOf(visibleVideos)

    /** Tüm videoları verilen yılın en yeni videosundan başlatır (daha yeniler sona eklenir) */
    fun openYear(year: Int) {
        val visible = visibleVideos
        if (visible.isEmpty()) return
        val zone = ZoneId.systemDefault()
        val start = visible.indexOfFirst { Instant.ofEpochMilli(it.dateMillis).atZone(zone).year <= year }
        if (start < 0) return
        source = visible
        items = visible.drop(start) + visible.take(start)
        openAlbum = Album(Album.ALL, str(R.string.all_videos), visible.size, visible.first())
    }

    // --- Tarihte bugün (Anılar)

    /** Geçmiş yıllarda bugün / bu hafta çekilmiş videolar (gizli klasörler hariç) */
    fun memories(): List<VideoItem> = Memories.find(visibleVideos)

    /** Bugünün seçimi ve ait olduğu içerik türü */
    private var daily by mutableStateOf<Pair<MediaMode, DailyPicks>?>(null)

    /** Gün ya da içerik türü değiştiyse bugünün karelerini seçer; bugün için seçilmişse aynı kalır */
    fun refreshDaily() {
        val mode = stats.mediaMode
        val visible = visibleVideos
        if (visible.isEmpty()) return
        val saved = stats.dailyPicks(mode)
        val picks = pickDaily(visible, saved, LocalDate.now(), ::tasteOf, System.currentTimeMillis())
        if (picks != saved) stats.saveDailyPicks(mode, picks)
        daily = mode to picks
        DailyReelWidget.sync(getApplication(), todayReel())
    }

    /** "BUGÜN" düğmesinin makarası: önce geçmiş yıllarda bugünler, sonra bugün için seçilenler */
    fun todayReel(memories: List<VideoItem> = memories()): List<VideoItem> =
        dailyReel(memories, visibleVideos, daily?.takeIf { it.first == stats.mediaMode }?.second)

    /** Bugünün makarasını dokunulan videodan başlatır */
    fun openToday(first: VideoItem) {
        val list = todayReel()
        if (list.isEmpty()) return
        source = list
        items = startingAt(list, first)
        val title = if (list.size == memories().size) R.string.memories else R.string.today_reel_title
        openAlbum = Album(Album.MEMORIES, str(title), list.size, first)
    }

    // --- Aylık özet

    /** Özet ekranında seçilebilecek aylar (en yeniden eskiye) */
    fun availableMonths(): List<YearMonth> = stats.availableMonths()

    /**
     * Verilen ayın izleme ve temizlik özeti. Gizlenen klasörlerin videoları ve adları özette
     * görünmez (PIN'siz açılabiliyordu).
     */
    fun monthlyRecap(month: YearMonth = YearMonth.now()): MonthlyRecap = buildMonthlyRecap(
        month = month,
        allVideos = visibleVideos,
        folders = visibleFolders,
        viewsByKey = stats.monthViews(month),
        activeDays = stats.monthActiveDays(month),
        cleanedBytes = stats.monthCleanedBytes(month),
        newLikes = stats.monthLikedCount(month),
        lastViewedAtOf = { stats.stat(it).lastViewedAt },
        albumNameOf = ::albumNameOf,
        mode = stats.mediaMode,
    )

    // --- Yıl özeti

    /** Verilen yılın özeti; gizlenen klasörlerin videoları sayılmaz */
    fun yearRecap(year: Int): YearRecap = buildYearRecap(
        year = year,
        videos = visibleVideos,
        dayViews = stats.yearDayViews(year),
        cleanedByDay = stats.yearCleaned(year),
        activeDays = stats.yearActiveDays(year),
        likedCount = stats.yearLikedCount(year),
    )

    /** Yıl özetinde en çok izlenenleri dokunulan videodan başlatır */
    fun openYearTop(recap: YearRecap, first: VideoItem) {
        val list = recap.top.map { it.video }
        if (list.isEmpty()) return
        source = list
        items = startingAt(list, first)
        openAlbum = Album(Album.YEAR_RECAP, str(R.string.year_recap_title, recap.year), list.size, first)
    }

    /** Aylık özetteki videoları dokunulan videodan başlayarak Reels ekranında açar */
    fun openMonthly(month: YearMonth, first: VideoItem) {
        val viewsByKey = stats.monthViews(month)
        val byKey = visibleVideos.associateBy { it.key }
        val ordered = viewsByKey.entries
            .sortedByDescending { it.value }
            .mapNotNull { byKey[it.key] }
        if (ordered.isEmpty()) return
        source = ordered
        items = startingAt(ordered, first)
        openAlbum = Album(Album.MONTHLY, formatMonth(month), ordered.size, first)
    }

    // --- Başarımlar

    /** Yeni açılan başarımlar; ekranda kutlama gösterilince boşaltılır */
    var newlyUnlocked by mutableStateOf<List<Achievement>>(emptyList())
        private set

    fun achievementInput(): AchievementInput {
        val watched = stats.watchedKeys()
        val (foldersVisited, totalFolders) = folderAchievementCounts(watched, visibleVideos, visibleFolders)
        return AchievementInput(
            watchedVideos = watched.size.toLong(),
            likes = stats.totalLikes.toLong(),
            favorites = favoriteIds.size.toLong(),
            foldersVisited = foldersVisited,
            totalFolders = totalFolders,
            cleanedBytes = stats.cleanedTotal,
        )
    }

    /**
     * Koşulu sağlanıp henüz açılmamış başarımları açar.
     * Önceki kurulumdan kalma yedek varsa klasör sorusu geçilmeden çalışmaz (bkz. [achievementsReady]).
     * [silent] true ise (ör. klasör geri yüklendiğinde) başarım kaydedilir ama üstte kutlama gösterilmez.
     */
    fun checkAchievements(silent: Boolean = false) {
        if (!loaded || !achievementsReady(setupCompleted, oldBackup)) return
        val input = achievementInput()
        val fresh = achievements.filter { it.id !in stats.unlocked && it.isUnlocked(input) }
        if (fresh.isEmpty()) return
        stats.recordUnlocked(fresh.map { it.id })
        if (!silent) {
            newlyUnlocked = newlyUnlocked + fresh
        }
    }

    fun consumeUnlocked() {
        newlyUnlocked = emptyList()
    }

    fun coverOf(albumId: String): VideoItem? = folders.firstOrNull { it.id == albumId }?.cover

    fun albumNameOf(item: VideoItem): String = folders.firstOrNull { it.id == item.albumId }?.name ?: item.albumName ?: str(if (item.isPhoto) R.string.photo else R.string.video)

    fun open(album: Album) {
        val visible = visibleVideos
        source = when (album.id) {
            Album.ALL -> visible
            Album.LIKED -> visible.filter { isLiked(it) }
            Album.FAVORITES -> visible.filter { isFavorite(it) }
            else -> if (album.id.startsWith(Album.PLAYLIST_PREFIX)) {
                stats.playlists.firstOrNull { Album.PLAYLIST_PREFIX + it.id == album.id }?.let(::playlistItems).orEmpty()
            } else {
                all.filter { it.albumId == album.id }
            }
        }
        items = orderForAlbum(album.id, source, sortOrder, ::viewsOf, ::tasteOf)
        resetDeleteMode()
        openAlbum = album
    }

    fun close() {
        resetDeleteMode()
        openedFromOutside = false
        openAlbum = null
    }

    private fun resetDeleteMode() {
        deleteMode = false
        deleteFilter = null
        itemsBeforeDeleteMode = emptyList()
    }

    /** Test için: verilen videoyu "Tüm videolar" listesinin başında açar. */
    fun openVideo(id: Long) {
        if (!loaded) {
            pendingVideoId = id
            return
        }
        pendingVideoId = null
        val target = all.firstOrNull { it.id == id } ?: return
        source = all
        items = listOf(target) + all.filter { it.id != id }
        openAlbum = Album(Album.ALL, str(R.string.all_videos), all.size, all.first())
    }

    /**
     * "Şununla aç": video galerideyse "Tüm videolar" o videodan başlar, kaydırınca diğerleri gelir.
     * Galeride değilse (ör. sohbetten doğrudan açılan dosya) sadece o video oynar.
     */
    fun openExternal(uri: Uri, type: String?) {
        if (uri == handledExternal) return
        if (!loaded) {
            pendingExternal = uri to type
            return
        }
        pendingExternal = null
        handledExternal = uri
        viewModelScope.launch {
            val app = getApplication<Application>()
            val match = withContext(Dispatchers.IO) { ExternalVideo.match(app, uri, allVideos) }
            if (match != null) {
                val visible = visibleVideos
                source = visible
                items = listOf(match) + sortVideos(visible.filter { it.id != match.id }, sortOrder, ::viewsOf, ::tasteOf)
                resetDeleteMode()
                openedFromOutside = true
                openAlbum = Album(Album.ALL, str(R.string.all_videos), visible.size, match)
                return@launch
            }
            val single = withContext(Dispatchers.IO) { ExternalVideo.describe(app, uri, type) } ?: return@launch
            source = listOf(single)
            items = source
            resetDeleteMode()
            openedFromOutside = true
            openAlbum = Album(Album.EXTERNAL, single.name, 1, single)
        }
    }

    /** Sırayı değiştirir; o an bakılan video ekranda kalsın diye yeni indeksini döndürür. */
    fun setSortOrder(order: SortOrder, currentId: Long?): Int {
        stats.updateSortOrder(order)
        val current = source.firstOrNull { it.id == currentId }
        items = if (order.mixed && current != null) {
            listOf(current) + sortVideos(source.filter { it.id != currentId }, order, ::viewsOf, ::tasteOf)
        } else {
            sortVideos(source, order, ::viewsOf, ::tasteOf)
        }
        return items.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
    }

    // --- Arama

    /** Görünür videolarda (gizli klasörler hariç) dosya, klasör ve yıl araması */
    fun search(query: String): List<VideoItem> = searchVideos(visibleVideos, query)

    /** Arama sonuçlarını dokunulandan başlatır; kaydırınca ızgaradaki sırayla devam eder */
    fun openSearch(results: List<VideoItem>, first: VideoItem, query: String) {
        if (results.none { it.id == first.id }) return
        source = results
        items = startingAt(results, first)
        resetDeleteMode()
        openAlbum = Album(Album.SEARCH, "“${query.trim()}”", results.size, first)
    }

    fun isLiked(item: VideoItem): Boolean = stats.stat(item.key).liked

    /**
     * Bu açılışta beğenilenler. Kaydedilmez: uygulama kapatılınca kalp boşalır ama beğeni sayısı
     * kalır; yeniden beğenince sayı bir artar.
     */
    private val likedThisSession = mutableStateSetOf<String>()

    /** Kalp dolu mu: bu açılışta beğenildi mi */
    fun isLikedNow(item: VideoItem): Boolean = item.key in likedThisSession

    fun likesOf(item: VideoItem): Int = stats.stat(item.key).likes

    fun viewsOf(item: VideoItem): Int = stats.stat(item.key).views

    /** "Senin için" sırasının baktığı geçmiş */
    private fun tasteOf(item: VideoItem): Taste {
        val stat = stats.stat(item.key)
        return Taste(views = stat.views, loved = stat.liked || isFavorite(item), likes = stat.likes, lastViewedAt = stat.lastViewedAt)
    }

    /** Kalbe basma: bu açılışta beğenilmediyse bir beğeni ekler, beğenildiyse onu geri alır */
    fun toggleLike(item: VideoItem) {
        if (likedThisSession.remove(item.key)) {
            stats.removeLike(item.key)
        } else {
            likedThisSession.add(item.key)
            stats.addLike(item.key)
        }
        checkAchievements()
    }

    /** Kalbe basılı tutunca: önceki açılışlarda verilmiş olsa da bir beğeniyi geri alır */
    fun removeOneLike(item: VideoItem) {
        likedThisSession.remove(item.key)
        stats.removeLike(item.key)
    }

    /** Bütün beğenileri siler; video Beğendiklerin'den çıkar, temizlikte artık korunmaz */
    fun clearLikes(item: VideoItem) {
        likedThisSession.remove(item.key)
        stats.clearLikes(item.key)
    }

    /** Çift dokunma: Instagram'daki gibi sadece beğenir, beğeniyi geri almaz */
    fun like(item: VideoItem) {
        if (likedThisSession.add(item.key)) stats.addLike(item.key)
        checkAchievements()
    }

    fun addView(item: VideoItem) {
        stats.addView(item.key)
        checkAchievements()
    }

    /** 0.2–0.3'te beğenilenleri (galeri numarasıyla tutuluyordu) bir kez yeni kayda taşır */
    private fun migrateOldLikes() {
        val oldLikes = LikesStore(getApplication())
        val ids = oldLikes.load()
        if (ids.isEmpty()) return
        all.filter { it.id in ids && !isLiked(it) }.forEach { stats.addLike(it.key) }
        oldLikes.clear()
    }

    private fun buildFolders(videos: List<VideoItem>): List<Album> {
        // videolar yeniden eskiye sıralı, yani her grubun ilki en yenisi
        val groups = videos.groupBy { it.albumId }.map { (id, list) ->
            val first = list.first()
            Album(id, first.albumName ?: first.albumPath.substringAfterLast('/').ifEmpty { str(R.string.untitled) }, list.size, first)
        }
        // "Video" gibi aynı adlı klasörler varsa üst klasörü de yaz: "YTDLnis/Video"
        val duplicates = groups.groupingBy { it.name.lowercase() }.eachCount().filterValues { it > 1 }.keys
        return groups
            .map { album ->
                if (album.name.lowercase() !in duplicates) album
                else album.copy(name = album.cover.albumPath.split('/').takeLast(2).joinToString("/"))
            }
            .sortedByDescending { it.cover.dateMillis }
    }
}
