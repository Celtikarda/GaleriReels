package com.celtikarda.galerireels

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.MonthDay
import java.time.ZoneId
import java.time.ZonedDateTime

/*
 * "Geçen yıl bugün" bildiriminin hesapları. Android'e dokunmaz, MemoryNotifyTest ile denenir.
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
