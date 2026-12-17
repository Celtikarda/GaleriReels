package com.celtikarda.galerireels

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.MonthDay
import java.time.YearMonth
import java.time.ZoneId

/*
 * Yıl özeti (Wrapped benzeri hikâye kartları) hesapları. Android'e dokunmaz, YearRecapTest ile denenir.
 */

/** Özetin "izleyici tipi" kartı; sıralama eşitlikte hangisinin seçileceğini de belirler */
enum class ViewerType { REPEATER, WEEKEND, CLEANER, EXPLORER }

data class YearRecap(
    val year: Int,
    val totalViews: Int,
    val cleanedBytes: Long,
    /** İzleme olan aylar, eskiden yeniye */
    val months: List<Pair<YearMonth, Int>>,
    /** En çok izlenen 5 video */
    val top: List<RankedVideo>,
    /** Pazartesi'den Pazar'a 7 sayı */
    val weekdayViews: List<Int>,
    val type: ViewerType,
    val otherTypes: List<ViewerType>,
    /** İzlenen videoların kaçta kaçı en az 3 kez açıldı */
    val repeatShare: Float,
    val bestStreak: Int,
    val likedCount: Int,
    /** O yıl çekilen video sayısı (fotoğraflar sayılmaz) */
    val shotVideos: Int,
) {
    /** Çok az izleme varsa özet gösterilmez */
    val showable: Boolean get() = totalViews >= MIN_VIEWS
    val busiestMonth: YearMonth? get() = months.maxByOrNull { it.second }?.first
    val favoriteWeekday: DayOfWeek get() = DayOfWeek.of(weekdayViews.indices.maxBy { weekdayViews[it] } + 1)

    companion object {
        const val MIN_VIEWS = 10
    }
}

private val SHOW_FROM: MonthDay = MonthDay.of(12, 20)
private val SHOW_UNTIL: MonthDay = MonthDay.of(1, 15)
private const val GB = 1024L * 1024 * 1024

/** Bugün hangi yılın özeti gösterilir: 20 Aralık–31 Aralık o yıl, 1–15 Ocak bir önceki yıl; başka zaman yok */
fun recapYearFor(today: LocalDate): Int? {
    val md = MonthDay.from(today)
    return when {
        !md.isBefore(SHOW_FROM) -> today.year
        !md.isAfter(SHOW_UNTIL) -> today.year - 1
        else -> null
    }
}

/**
 * [dayViews]: gün ("2026-03-02") → video anahtarı → o gün kaç kez izlendi. Sadece [videos] içindeki
 * (görünen) videolar sayılır; gizli klasörler ve silinmiş videolar özete girmez.
 */
fun buildYearRecap(
    year: Int,
    videos: List<VideoItem>,
    dayViews: Map<String, Map<String, Int>>,
    cleanedByDay: Map<String, Long>,
    activeDays: Set<String>,
    likedCount: Int,
    zone: ZoneId = ZoneId.systemDefault(),
): YearRecap {
    val prefix = "$year-"
    val byKey = videos.associateBy { it.key }
    val perVideo = HashMap<String, Int>()
    val perMonth = HashMap<YearMonth, Int>()
    val weekdays = IntArray(7)
    for ((day, counts) in dayViews) {
        if (!day.startsWith(prefix)) continue
        val date = runCatching { LocalDate.parse(day) }.getOrNull() ?: continue
        for ((key, count) in counts) {
            if (count <= 0 || key !in byKey) continue
            perVideo[key] = (perVideo[key] ?: 0) + count
            val month = YearMonth.from(date)
            perMonth[month] = (perMonth[month] ?: 0) + count
            weekdays[date.dayOfWeek.value - 1] += count
        }
    }
    val total = perVideo.values.sum()
    val cleaned = cleanedByDay.filterKeys { it.startsWith(prefix) }.values.sum()
    val repeatShare = if (perVideo.isEmpty()) 0f else perVideo.values.count { it >= 3 }.toFloat() / perVideo.size
    val weekendShare = if (total == 0) 0f else (weekdays[5] + weekdays[6]).toFloat() / total

    val type = when {
        repeatShare >= 0.4f -> ViewerType.REPEATER
        weekendShare > 0.4f -> ViewerType.WEEKEND
        cleaned > GB -> ViewerType.CLEANER
        else -> ViewerType.EXPLORER
    }

    return YearRecap(
        year = year,
        totalViews = total,
        cleanedBytes = cleaned,
        months = perMonth.entries.sortedBy { it.key }.map { it.key to it.value },
        top = perVideo.entries.sortedByDescending { it.value }.take(5).map { RankedVideo(byKey.getValue(it.key), it.value) },
        weekdayViews = weekdays.toList(),
        type = type,
        otherTypes = ViewerType.entries.filter { it != type },
        repeatShare = repeatShare,
        bestStreak = StatsStore.computeBestStreak(activeDays.filterTo(HashSet()) { it.startsWith(prefix) }),
        likedCount = likedCount,
        shotVideos = videos.count { !it.isPhoto && Instant.ofEpochMilli(it.dateMillis).atZone(zone).year == year },
    )
}
