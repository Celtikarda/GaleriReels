package com.celtikarda.galerireels

import java.time.LocalDate
import kotlin.random.Random

/*
 * "Bugünün makarası": her gün değişen 10 kare. Android'e dokunmaz, DailyReelTest ile denenir.
 */

/** Bir günün seçimi; saklanır ki izledikçe değişmesin ve ertesi gün aynıları gelmesin */
data class DailyPicks(val day: LocalDate, val keys: List<String>) {
    fun encode(): String = (listOf(day.toString()) + keys).joinToString("\n")

    companion object {
        fun decode(text: String?): DailyPicks? {
            val lines = text?.split("\n") ?: return null
            val day = runCatching { LocalDate.parse(lines.first()) }.getOrNull() ?: return null
            return DailyPicks(day, lines.drop(1))
        }
    }
}

const val DAILY_SIZE = 10
/** Makaraya girebilecek ([dailyPool]) bundan az öğesi olan galeride makara doldurulmaz: birkaç günde hep aynı kareler dönerdi */
const val DAILY_MIN_GALLERY = 20
/** Makara kısa bir mola için; uzun videolar seçilmez */
private const val DAILY_MAX_MS = 3 * 60_000L

/** Makaraya girebilecekler: kısa olanlar, her dosyadan bir tane */
fun dailyPool(visible: List<VideoItem>): List<VideoItem> =
    visible.filter { it.durationMs <= DAILY_MAX_MS }.distinctBy { it.key }

/**
 * Bugünün seçimi: "Senin için" sırasının başındakiler, dünküler hariç. Bugün için seçim varsa korunur;
 * eksikse (sınırlı izinle az öğe varken seçilmişse, silinen ya da gizlenen varsa) üstü tamamlanır.
 */
fun pickDaily(
    visible: List<VideoItem>, previous: DailyPicks?, today: LocalDate, tasteOf: (VideoItem) -> Taste, now: Long, random: Random = Random.Default,
): DailyPicks {
    val there = visible.mapTo(HashSet()) { it.key }
    val keys = previous?.takeIf { it.day == today }?.keys.orEmpty().filter { it in there }
    if (keys.size >= DAILY_SIZE) return DailyPicks(today, keys)
    val shown = previous?.keys.orEmpty().toSet()
    val pool = dailyPool(visible).filter { it.key !in shown }
    return DailyPicks(today, keys + forYouOrder(pool, tasteOf, now, random).take(DAILY_SIZE - keys.size).map { it.key })
}

/** BUGÜN düğmesinin makarası: önce geçmiş yıllarda bu hafta çekilenler, sonra [picks] ile 10'a tamamlanır */
fun dailyReel(memories: List<VideoItem>, visible: List<VideoItem>, picks: DailyPicks?): List<VideoItem> {
    if (picks == null || memories.size >= DAILY_SIZE || dailyPool(visible).size < DAILY_MIN_GALLERY) return memories
    val shown = memories.mapTo(HashSet()) { it.key }
    val byKey = HashMap<String, VideoItem>()
    visible.forEach { byKey.putIfAbsent(it.key, it) }
    return memories + picks.keys.filter { it !in shown }.mapNotNull { byKey[it] }.take(DAILY_SIZE - memories.size)
}
