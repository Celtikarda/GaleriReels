package com.celtikarda.galerireels

import com.celtikarda.galerireels.ui.localDate
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/**
 * Geçmiş yıllarda bugün (ya da bu hafta, ±3 gün içinde) çekilmiş videoları bulur.
 */
object Memories {

    private const val WINDOW_DAYS = 3L

    /**
     * Tarihin [today]'e en yakın yıl dönümü, [WINDOW_DAYS] içindeyse. Çekildiği yıl yıl dönümü
     * sayılmaz: yoksa 1 Ocak'ta dünkü video "1 yıl önce" çıkardı. 29 Şubat, artık olmayan yılda 28 Şubat olur.
     */
    private fun nearestAnniversary(date: LocalDate, today: LocalDate): LocalDate? =
        (today.year - 1..today.year + 1)
            .filter { it > date.year }
            .map { date.withYear(it) }
            .minByOrNull { abs(ChronoUnit.DAYS.between(it, today)) }
            ?.takeIf { abs(ChronoUnit.DAYS.between(it, today)) <= WINDOW_DAYS }

    /** Verilen tarihin [today] ile yıl dönümü farkı (gün olarak, 0 = tam bugün); yakınında yıl dönümü yoksa null */
    internal fun anniversaryDistanceDays(date: LocalDate, today: LocalDate): Long? =
        nearestAnniversary(date, today)?.let { abs(ChronoUnit.DAYS.between(it, today)) }

    /** Geçmiş yıllarda bu hafta çekilmiş videolar (önce tam bugün olanlar, sonra yeniden eskiye) */
    fun find(videos: List<VideoItem>, today: LocalDate = LocalDate.now()): List<VideoItem> =
        videos
            .mapNotNull { video ->
                val dist = anniversaryDistanceDays(localDate(video.dateMillis), today) ?: return@mapNotNull null
                video to dist
            }
            .sortedWith(compareBy<Pair<VideoItem, Long>> { it.second }.thenByDescending { it.first.dateMillis })
            .map { it.first }

    /** Videonun kaç yıl önce çekildiği (31 Aralık 2025, 1 Ocak 2027'de 1 yıldır: takvim yılı değil yıl dönümü sayılır) */
    fun yearsAgo(video: VideoItem, today: LocalDate = LocalDate.now()): Int {
        val date = localDate(video.dateMillis)
        return ((nearestAnniversary(date, today)?.year ?: today.year) - date.year).coerceAtLeast(1)
    }

    /** Ana ekranda başlığın altında gösterilecek özet yazı: ör. "1 ve 3 yıl önce bu hafta" */
    fun summaryText(memories: List<VideoItem>, today: LocalDate = LocalDate.now()): String {
        if (memories.isEmpty()) return ""
        val years = memories.map { yearsAgo(it, today) }.distinct().sorted()
        val exactToday = memories.any { anniversaryDistanceDays(localDate(it.dateMillis), today) == 0L }
        val yearsText = when (years.size) {
            1 -> "${years[0]}"
            else -> str(R.string.list_two, years.dropLast(1).joinToString(", "), years.last())
        }
        val whenText = plural(if (exactToday && years.size == 1) R.plurals.memories_today else R.plurals.memories_week, years.last(), yearsText)
        return "$whenText · " + plural(R.plurals.n_videos, memories.size, memories.size)
    }
}
