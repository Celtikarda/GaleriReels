package com.celtikarda.galerireels

/** Başarımların hesaplandığı sayılar (hepsi kayıtlı verilerden çıkar) */
class AchievementInput(
    /** En az bir kez izlenmiş farklı video sayısı */
    val watchedVideos: Long,
    val likes: Long,
    val favorites: Long,
    /** En az bir videosu izlenmiş klasör sayısı */
    val foldersVisited: Long,
    val totalFolders: Long,
    val cleanedBytes: Long,
)

class Achievement(
    val id: String,
    /** Rozetteki çizgi ikon (res/drawable/ic_ach_*) */
    @androidx.annotation.DrawableRes val icon: Int,
    @androidx.annotation.StringRes private val titleRes: Int,
    @androidx.annotation.StringRes private val descriptionRes: Int,
    /** Açılması için gereken değer */
    val target: Long,
    val progress: (AchievementInput) -> Long,
    /** İlerleme yazısı, ör. "340 MB / 1 GB" (yoksa "73 / 100") */
    val format: ((Long) -> String)? = null,
) {
    val title: String get() = str(titleRes)
    val description: String get() = str(descriptionRes)

    fun isUnlocked(input: AchievementInput): Boolean = progress(input) >= target
}

private const val MB = 1024L * 1024
private const val GB = 1024L * MB

private fun megabytes(bytes: Long): String =
    if (bytes >= GB) String.format(Strings.locale, "%.1f GB", bytes.toDouble() / GB)
    else "${bytes / MB} MB"

/**
 * Bütün başarımlar, ekranda bu sırayla görünür. Sadece arşivi keşfetmeyi ve yer açmayı ödüllendirir;
 * izlenme sayısı ve günlük seri rozetleri 1.4'te çıkarıldı (eski kayıtlarda kalan id'ler sayılmaz).
 */
val achievements: List<Achievement> = listOf(
    Achievement("watched_50", R.drawable.ic_ach_compass, R.string.ach_watched_50_t, R.string.ach_watched_50_d, 50, { it.watchedVideos }),
    Achievement("watched_250", R.drawable.ic_ach_map, R.string.ach_watched_250_t, R.string.ach_watched_250_d, 250, { it.watchedVideos }),
    Achievement(
        "folders_all", R.drawable.ic_ach_folders, R.string.ach_folders_t, R.string.ach_folders_d, 1,
        { if (it.totalFolders > 0 && it.foldersVisited >= it.totalFolders) 1 else 0 },
        format = { "" },
    ),
    Achievement("likes_10", R.drawable.ic_ach_heart, R.string.ach_likes_t, R.string.ach_likes_d, 10, { it.likes }),
    Achievement("favorites_10", R.drawable.ic_ach_star, R.string.ach_fav_t, R.string.ach_fav_d, 10, { it.favorites }),
    Achievement("clean_100mb", R.drawable.ic_ach_broom, R.string.ach_100mb_t, R.string.ach_100mb_d, 100 * MB, { it.cleanedBytes }, ::megabytes),
    Achievement("clean_1gb", R.drawable.ic_ach_bucket, R.string.ach_1gb_t, R.string.ach_1gb_d, GB, { it.cleanedBytes }, ::megabytes),
    Achievement("clean_10gb", R.drawable.ic_ach_plow, R.string.ach_10gb_t, R.string.ach_10gb_d, 10 * GB, { it.cleanedBytes }, ::megabytes),
)

/** Açılmış başarım sayısı; listeden çıkarılmış eski rozetlerin kayıtta kalan id'leri sayılmaz */
fun unlockedCount(unlocked: Map<String, Long>): Int = achievements.count { it.id in unlocked }

/**
 * "Bütün klasörler" başarımı için (gezilen, toplam) görünür klasör sayıları.
 * Gizlenen klasörler ve onların içindeki videolar sayılmaz.
 */
internal fun folderAchievementCounts(
    watchedKeys: Set<String>,
    visibleVideos: List<VideoItem>,
    visibleFolders: List<Album>,
): Pair<Long, Long> {
    val visibleFolderIds = visibleFolders.mapTo(HashSet()) { it.id }
    val albumOfKey = visibleVideos.associate { it.key to it.albumId }
    val visited = watchedKeys.mapNotNullTo(HashSet()) { key -> albumOfKey[key]?.takeIf { it in visibleFolderIds } }.size.toLong()
    return visited to visibleFolders.size.toLong()
}
