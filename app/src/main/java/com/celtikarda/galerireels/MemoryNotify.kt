package com.celtikarda.galerireels

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/*
 * Akşam bildiriminin hesapları ("Geçen yıl bugün", günün makarası, yıl özeti). Android'e dokunmaz, MemoryNotifyTest ile denenir.
 * Ana ekrandaki "Tarihte bugün" ±3 günü gösterir; bildirim sadece tam bugünü sayar.
 */

/** Bildirimin atıldığı saat */
val NOTIFY_TIME: LocalTime = LocalTime.of(19, 0)

private fun dateOf(video: VideoItem, zone: ZoneId): LocalDate = Instant.ofEpochMilli(video.dateMillis).atZone(zone).toLocalDate()

/** Geçmiş yıllarda tam bugün çekilmiş, gizli klasörde olmayan videolar (en yeni önce) */
fun exactDayMemories(videos: List<VideoItem>, today: LocalDate, hiddenAlbums: Set<String>, zone: ZoneId = ZoneId.systemDefault()): List<VideoItem> =
    videos
        .filter { it.albumId !in hiddenAlbums && Memories.anniversaryDistanceDays(dateOf(it, zone), today) == 0L }
        .sortedByDescending { it.dateMillis }

/** Bu videolar kaç yıl önceden: [1, 3] */
fun memoryYears(memories: List<VideoItem>, today: LocalDate, zone: ZoneId = ZoneId.systemDefault()): List<Int> =
    memories.map { today.year - dateOf(it, zone).year }.distinct().sorted()

/** Bir sonraki bildirim zamanı: bugün 19:00 geçmediyse bugün, geçtiyse yarın */
fun nextTrigger(now: ZonedDateTime): ZonedDateTime {
    val today = now.with(NOTIFY_TIME).withSecond(0).withNano(0)
    return if (now.isBefore(today)) today else today.plusDays(1)
}

/** 31 Aralık'ta "özetin hazır" bildirimi o yılın özeti için atılır */
fun recapNoticeYear(today: LocalDate): Int? = if (MonthDay.from(today) == MonthDay.of(12, 31)) today.year else null

/** Akşam bildiriminin türü */
enum class Notice { RECAP, MEMORY, DAILY }

/** Makara bildirimi yalnızca bu kadar gün girilmeyince gelir: her akşam gelen bildirim uygulamayı sildirir */
private val DAILY_NOTICE_DAYS = setOf(1, 3, 7, 14)

/** Uygulamaya en son kaç gün önce girildi (bugünse 0); hiç kayıt yoksa null */
fun daysAway(activeDays: Set<String>, today: LocalDate): Int? =
    activeDays.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.maxOrNull()
        ?.let { ChronoUnit.DAYS.between(it, today).toInt().coerceAtLeast(0) }

/**
 * Bu akşam atılacak bildirim. Bugün girildiyse yalnızca yılda bir gelen özet bildirimi atılır.
 * [gallery] makaraya girebilecek öğe sayısı ([dailyPool]): küçük galeride günlük makara doldurulmaz.
 */
fun eveningNotice(recap: Boolean, memories: Int, gallery: Int, daysAway: Int?): Notice? = when {
    recap -> Notice.RECAP
    daysAway == 0 -> null
    memories > 0 -> Notice.MEMORY
    gallery >= DAILY_MIN_GALLERY && daysAway in DAILY_NOTICE_DAYS -> Notice.DAILY
    else -> null
}
