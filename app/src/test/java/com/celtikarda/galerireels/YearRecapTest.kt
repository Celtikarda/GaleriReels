package com.celtikarda.galerireels

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class YearRecapTest {

    private val dummyUri: Uri by lazy {
        val field = sun.misc.Unsafe::class.java.getDeclaredField("theUnsafe").apply { isAccessible = true }
        (field.get(null) as sun.misc.Unsafe).allocateInstance(android.net.DummyUri::class.java) as Uri
    }

    private fun millis(date: String): Long =
        LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun item(id: Long, date: String = "2026-05-01", isPhoto: Boolean = false) = VideoItem(
        id = id, key = "k$id", name = "VID_$id.mp4", sizeBytes = 1_000, favorite = false, uri = dummyUri,
        dateMillis = millis(date), durationMs = 60_000, albumId = "DCIM/Camera", albumName = "Camera",
        albumPath = "DCIM/Camera", mimeType = null, width = 0, height = 0, isPhoto = isPhoto,
    )

    private val GB = 1024L * 1024 * 1024

    private fun recap(
        videos: List<VideoItem> = (1L..6).map { item(it) },
        days: Map<String, Map<String, Int>> = emptyMap(),
        cleaned: Map<String, Long> = emptyMap(),
        active: Set<String> = emptySet(),
        liked: Int = 0,
    ) = buildYearRecap(2026, videos, days, cleaned, active, liked, ZoneOffset.UTC)

    @Test
    fun recapYear_windows() {
        assertNull(recapYearFor(LocalDate.parse("2026-12-19")))
        assertEquals(2026, recapYearFor(LocalDate.parse("2026-12-20")))
        assertEquals(2026, recapYearFor(LocalDate.parse("2026-12-31")))
        assertEquals(2026, recapYearFor(LocalDate.parse("2027-01-01")))
        assertEquals(2026, recapYearFor(LocalDate.parse("2027-01-15")))
        assertNull(recapYearFor(LocalDate.parse("2027-01-16")))
        assertNull(recapYearFor(LocalDate.parse("2026-07-01")))
    }

    @Test
    fun countsOnlyThatYearAndVisibleVideos() {
        val r = recap(
            videos = listOf(item(1), item(2)),
            days = mapOf(
                "2026-03-02" to mapOf("k1" to 4, "k2" to 1, "hidden" to 9),
                "2025-12-31" to mapOf("k1" to 50),
                "2027-01-01" to mapOf("k1" to 50),
            ),
            cleaned = mapOf("2026-04-01" to 300L, "2025-04-01" to 999L),
        )
        assertEquals(5, r.totalViews)
        assertEquals(300L, r.cleanedBytes)
    }

    @Test
    fun topIsSortedAndCappedAt5() {
        val views = (1..7).associate { "k$it" to it }
        val r = recap(videos = (1L..7).map { item(it) }, days = mapOf("2026-02-02" to views))
        assertEquals(listOf(7L, 6L, 5L, 4L, 3L), r.top.map { it.video.id })
        assertEquals(7, r.top.first().views)
    }

    @Test
    fun weekdayViews_mondayFirst() {
        // 2026-12-14 Pazartesi, 2026-12-20 Pazar
        val r = recap(days = mapOf("2026-12-14" to mapOf("k1" to 2), "2026-12-20" to mapOf("k1" to 5)))
        assertEquals(listOf(2, 0, 0, 0, 0, 0, 5), r.weekdayViews)
        assertEquals(DayOfWeek.SUNDAY, r.favoriteWeekday)
    }

    @Test
    fun months_onlyMonthsWithViews_inOrder() {
        val r = recap(days = mapOf("2026-12-01" to mapOf("k1" to 3), "2026-10-05" to mapOf("k2" to 1), "2026-10-06" to mapOf("k2" to 1)))
        assertEquals(listOf(YearMonth.of(2026, 10) to 2, YearMonth.of(2026, 12) to 3), r.months)
        assertEquals(YearMonth.of(2026, 12), r.busiestMonth)
    }

    @Test
    fun type_repeater_whenManyVideosWatched3Times() {
        val r = recap(days = mapOf("2026-03-02" to mapOf("k1" to 3, "k2" to 4, "k3" to 1)))
        assertEquals(ViewerType.REPEATER, r.type)
        assertEquals(2f / 3f, r.repeatShare, 0.001f)
        assertEquals(3, r.otherTypes.size)
        assertFalse(ViewerType.REPEATER in r.otherTypes)
    }

    @Test
    fun type_weekend_whenOver40PercentOnWeekend() {
        // 2026-12-19 Cumartesi
        val r = recap(days = mapOf("2026-12-19" to mapOf("k1" to 1, "k2" to 1, "k3" to 1), "2026-12-15" to mapOf("k4" to 1, "k5" to 1)))
        assertEquals(ViewerType.WEEKEND, r.type)
    }

    @Test
    fun type_cleaner_whenOver1GbCleaned() {
        val r = recap(days = mapOf("2026-12-15" to mapOf("k1" to 1)), cleaned = mapOf("2026-11-01" to 2 * GB))
        assertEquals(ViewerType.CLEANER, r.type)
    }

    @Test
    fun type_explorer_otherwise() {
        val r = recap(days = mapOf("2026-12-15" to mapOf("k1" to 1, "k2" to 1)))
        assertEquals(ViewerType.EXPLORER, r.type)
    }

    @Test
    fun streakLikesAndShotVideos() {
        val r = recap(
            videos = listOf(item(1, "2026-01-10"), item(2, "2025-06-01"), item(3, "2026-02-02", isPhoto = true)),
            active = setOf("2026-03-01", "2026-03-02", "2026-03-03", "2025-12-30", "2025-12-31", "2026-01-01"),
            liked = 4,
        )
        assertEquals(3, r.bestStreak)
        assertEquals(4, r.likedCount)
        assertEquals(1, r.shotVideos)
    }

    @Test
    fun showable_needs10Views() {
        assertFalse(recap(days = mapOf("2026-12-15" to mapOf("k1" to 9))).showable)
        assertTrue(recap(days = mapOf("2026-12-15" to mapOf("k1" to 10))).showable)
    }
}
