package com.celtikarda.galerireels

/** "Son izlediklerin"de bir kare */
data class RecentItem(val video: VideoItem, val views: Int)

/**
 * Ana ekranda görünen her şeyin hesaplanmış hâli ([GalleryViewModel.homeData]). Yüzlerce videoda
 * hesap uzun sürdüğü için arka planda yapılır; ekran yalnızca bu hazır paketi gösterir.
 */
data class HomeData(
    val mode: MediaMode,
    /** Seçicideki sayılar */
    val counts: Map<MediaMode, Int>,
    /** Tüm videolar, Favoriler, Beğendiklerin */
    val collections: List<Album>,
    val folders: List<Album>,
    val hiddenCount: Int,
    val recap: MonthlyRecap,
    val yearRecap: YearRecap?,
    val memories: List<VideoItem>,
    /** "BUGÜN" düğmesinin makarası: [memories] ve bugün için seçilenler */
    val today: List<VideoItem>,
    val reels: List<MonthReel>,
    val mosaic: List<MosaicTile>,
    val mostLiked: List<VideoItem>,
    val years: List<Int>,
    val recent: List<RecentItem>,
    /** Temizlikle boşaltılabilecek yer (bayt) */
    val freeable: Long,
) {
    /**
     * İçeriği [old] ile aynı olan bölümlerin eski nesnesini kullanır. Compose nesnesi değişmeyen
     * bölümü atlar: bir video izlenince yalnızca sayısı değişen kutular yenilenir.
     */
    fun reusing(old: HomeData): HomeData = if (this == old) old else copy(
        counts = counts.orOld(old.counts),
        collections = collections.orOld(old.collections),
        folders = folders.orOld(old.folders),
        recap = recap.orOld(old.recap),
        yearRecap = yearRecap.orOld(old.yearRecap),
        memories = memories.orOld(old.memories),
        today = today.orOld(old.today),
        reels = reels.orOld(old.reels),
        mosaic = mosaic.orOld(old.mosaic),
        mostLiked = mostLiked.orOld(old.mostLiked),
        years = years.orOld(old.years),
        recent = recent.orOld(old.recent),
    )

    private fun <T> T.orOld(old: T): T = if (this == old) old else this
}
