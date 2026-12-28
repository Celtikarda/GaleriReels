package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class MemoryNotifyTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private fun item(id: Long, date: String, albumId: String = "DCIM/Camera") = VideoItem(
        id = id, key = "k$id", name = "VID_$id.mp4", sizeBytes = 1_000, favorite = false, uri = dummyUri,
        dateMillis = LocalDate.parse(date).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), durationMs = 60_000,
        albumId = albumId, albumName = "Camera", albumPath = albumId, mimeType = null, width = 0, height = 0,
    )

    private val today = LocalDate.parse("2026-12-16")

    @Test
    fun exactDay_onlyDistanceZero() {
        val list = listOf(item(1, "2025-12-16"), item(2, "2025-12-15"), item(3, "2023-12-16"), item(4, "2025-12-19"))
        assertEquals(listOf(1L, 3L), exactDayMemories(list, today, emptySet(), ZoneOffset.UTC).map { it.id })
    }

    @Test
    fun exactDay_excludesThisYearAndHiddenAlbums() {
        val list = listOf(item(1, "2026-12-16"), item(2, "2025-12-16", albumId = "Gizli"), item(3, "2024-12-16"))
        assertEquals(listOf(3L), exactDayMemories(list, today, setOf("Gizli"), ZoneOffset.UTC).map { it.id })
    }

    @Test
    fun exactDay_leapDayShowsOnFeb28() {
        val list = listOf(item(1, "2024-02-29"))
        assertEquals(listOf(1L), exactDayMemories(list, LocalDate.parse("2026-02-28"), emptySet(), ZoneOffset.UTC).map { it.id })
    }

    @Test
    fun memoryYears_sortedDistinct() {
        val list = listOf(item(1, "2023-12-16"), item(2, "2025-12-16"), item(3, "2025-12-16"))
        assertEquals(listOf(1, 3), memoryYears(list, today, ZoneOffset.UTC))
    }

    @Test
    fun nextTrigger_beforeAndAfter19() {
        val morning = ZonedDateTime.of(2026, 12, 16, 9, 0, 0, 0, ZoneOffset.UTC)
        assertEquals(ZonedDateTime.of(2026, 12, 16, 19, 0, 0, 0, ZoneOffset.UTC), nextTrigger(morning))
        val evening = ZonedDateTime.of(2026, 12, 16, 19, 0, 0, 0, ZoneOffset.UTC)
        assertEquals(ZonedDateTime.of(2026, 12, 17, 19, 0, 0, 0, ZoneOffset.UTC), nextTrigger(evening))
    }

    @Test
    fun recapNoticeYear_onlyOnDec31() {
        assertEquals(2026, recapNoticeYear(LocalDate.parse("2026-12-31")))
        assertNull(recapNoticeYear(LocalDate.parse("2026-12-30")))
        assertNull(recapNoticeYear(LocalDate.parse("2027-01-01")))
    }

    @Test
    fun itemsIn_followsTheChosenMediaMode() {
        val video = item(1, "2025-12-16")
        val photo = item(2, "2025-12-17").copy(isPhoto = true)
        assertEquals(listOf(1L), itemsIn(MediaMode.VIDEOS, listOf(video), listOf(photo)).map { it.id })
        assertEquals(listOf(2L), itemsIn(MediaMode.PHOTOS, listOf(video), listOf(photo)).map { it.id })
        assertEquals(listOf(2L, 1L), itemsIn(MediaMode.ALL, listOf(video), listOf(photo)).map { it.id })
    }

    @Test
    fun daysAway_countsFromTheLastOpenedDay() {
        assertEquals(0, daysAway(setOf("2026-12-10", "2026-12-16"), today))
        assertEquals(3, daysAway(setOf("2026-12-13", "2026-12-01"), today))
        assertNull(daysAway(emptySet(), today))
        assertNull(daysAway(setOf("bozuk"), today))
    }

    private fun notice(recap: Boolean = false, memories: Int = 0, gallery: Int = 100, daysAway: Int? = 1) =
        eveningNotice(recap, memories, gallery, daysAway)

    @Test
    fun notice_staysSilentOnADayTheAppWasOpened() {
        assertNull(notice(daysAway = 0))
        assertNull(notice(memories = 2, daysAway = 0))
        assertEquals(Notice.RECAP, notice(recap = true, daysAway = 0))
    }

    @Test
    fun notice_memoryBeatsTheDailyReel() {
        assertEquals(Notice.MEMORY, notice(memories = 1, daysAway = 1))
        assertEquals(Notice.MEMORY, notice(memories = 1, daysAway = 5))
        assertEquals(Notice.MEMORY, notice(memories = 1, gallery = 3, daysAway = null))
    }

    @Test
    fun notice_dailyReelGetsRarerAndThenStops() {
        assertEquals(listOf(1, 3, 7, 14), (0..60).filter { notice(daysAway = it) == Notice.DAILY })
        assertNull(notice(daysAway = null))
    }

    @Test
    fun notice_noDailyReelInASmallGallery() {
        assertNull(notice(gallery = DAILY_MIN_GALLERY - 1))
        assertEquals(Notice.DAILY, notice(gallery = DAILY_MIN_GALLERY))
    }
}
